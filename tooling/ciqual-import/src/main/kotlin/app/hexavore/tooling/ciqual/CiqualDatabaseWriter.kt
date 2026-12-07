package app.hexavore.tooling.ciqual

import app.hexavore.domain.food.SearchText
import app.hexavore.domain.language.ContentLanguage
import app.hexavore.domain.nutrition.Macro
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.Types

/**
 * Écrit `ciqual.db`, livrée en lecture seule et remplacée en bloc : son schéma évolue sans
 * migration. Une langue est une ligne (`ciqual_name`), pas une colonne : une langue de plus
 * n'ajoute que des lignes.
 */
internal class CiqualDatabaseWriter(private val target: File) {
    fun write(
        foods: List<CiqualFood>,
        servings: List<CiqualServing>,
        shortNames: Map<ContentLanguage, List<CiqualShortName>>,
        completions: List<CiqualCompletion> = emptyList(),
        commonNames: Map<ContentLanguage, List<CiqualCommonName>> = emptyMap(),
    ) {
        target.parentFile.mkdirs()
        target.delete()

        DriverManager.getConnection("jdbc:sqlite:${target.absolutePath}").use { connection ->
            connection.autoCommit = false
            connection.createSchema()
            connection.insertFoods(foods, completions.groupBy { it.code })
            connection.insertNames(
                foods,
                shortNames.mapValues { (_, titles) -> titles.associate { it.code to it.shortName } },
                commonNames.mapValues { (_, names) -> names.groupBy({ it.code }, { it.name }) },
            )
            connection.insertServings(servings)
            connection.commit()
            // Une base en lecture seule se compacte ; VACUUM refuse une transaction.
            connection.autoCommit = true
            connection.createStatement().use { it.execute("VACUUM") }
        }
    }

    private fun Connection.createSchema() = createStatement().use { statement ->
        SCHEMA.forEach(statement::executeUpdate)
    }

    /** Ce qui ne dépend d'aucune langue : le code, le rayon, et les teneurs. */
    private fun Connection.insertFoods(foods: List<CiqualFood>, completions: Map<String, List<CiqualCompletion>>) {
        batch(INSERT_FOOD, foods.withIndex()) { (index, food) ->
            integer(index + 1)
            text(food.code)
            // Le nom de l'enumeration, pas un entier : la base est lue par d'autres
            // versions.
            text(food.category?.name)
            Nutrient.entries.forEach { real(food[it]) }
            // Les completions dans leurs propres colonnes : un nouvel import ne les ecrase
            // pas, et la lecture prefere la mesure.
            val estimated = completions[food.code].orEmpty().associate { it.macro.nutrient to it.value }
            ESTIMATED_NUTRIENTS.forEach { real(estimated[it]) }
        }
    }

    /**
     * Les libellés et leur index plein texte. Le `rowid` est explicite : le `docid` de
     * l'index doit désigner la même ligne. Un index pour toutes les langues, filtré par
     * `language`. L'index reçoit le libellé et les noms courants.
     */
    private fun Connection.insertNames(
        foods: List<CiqualFood>,
        shortNames: Map<ContentLanguage, Map<String, String>>,
        commonNames: Map<ContentLanguage, Map<String, List<String>>>,
    ) {
        // Aplati : la table et l'index parcourent la meme liste.
        val rows =
            foods.flatMap { food ->
                ContentLanguage.entries.map { language ->
                    Triple(food.code, language, food.label(language))
                }
            }

        batch(INSERT_NAME, rows.withIndex()) { (index, row) ->
            val (code, language, label) = row
            integer(index + 1)
            text(code)
            text(language.tag)
            text(label.name)
            text(SearchText.normalise(label.name))
            // `NULL` sans titre court : l'affichage reprend le libelle.
            text(shortNames[language]?.get(code))
            text(label.groupName)
            // Normalises, separes par `|`, que SearchText ne laisse jamais passer.
            text(commonNames[language]?.get(code)?.joinToString(COMMON_NAME_SEPARATOR))
        }

        batch(INSERT_FTS, rows.withIndex()) { (index, row) ->
            val (code, language, label) = row
            integer(index + 1)
            val names = commonNames[language]?.get(code).orEmpty()
            text((listOf(SearchText.normalise(label.name)) + names).joinToString(" "))
        }
    }

    private fun Connection.insertServings(servings: List<CiqualServing>) {
        val rows =
            servings.flatMap { serving ->
                ContentLanguage.entries.map { language -> Triple(serving, language, serving.label(language)) }
            }

        batch(INSERT_SERVING, rows) { (serving, language, label) ->
            text(serving.code)
            text(language.tag)
            text(label)
            real(serving.grams)
            integer(if (serving.isDefault) 1 else 0)
        }
    }

    private fun <T> Connection.batch(sql: String, rows: Iterable<T>, bind: Binding.(T) -> Unit) {
        prepareStatement(sql).use { statement ->
            rows.forEach { row ->
                Binding(statement).bind(row)
                statement.addBatch()
            }
            statement.executeBatch()
        }
    }

    /** Liaison positionnelle : l'ordre des appels est l'ordre des colonnes. */
    private class Binding(private val statement: PreparedStatement) {
        private var position = 0

        fun text(value: String?) = statement.setString(++position, value)

        fun integer(value: Int) = statement.setInt(++position, value)

        /** `setNull`, pas zéro : `NULL` veut dire inconnu. */
        fun real(value: Double?) {
            val parameter = ++position
            if (value == null) statement.setNull(parameter, Types.REAL) else statement.setDouble(parameter, value)
        }
    }

    internal companion object {
        /** `rowid`, `code`, `category`, puis les teneurs. */
        private const val FOOD_FIXED_COLUMNS = 3

        /**
         * Les six teneurs qu'une complétion peut porter, dans l'ordre de [Macro], pour le
         * schéma comme pour la liaison.
         */
        val ESTIMATED_NUTRIENTS: List<Nutrient> = Macro.entries.map { it.nutrient }

        val SCHEMA =
            listOf(
                """
                CREATE TABLE ciqual_food (
                    rowid INTEGER PRIMARY KEY,
                    code TEXT NOT NULL UNIQUE,
                    category TEXT,
                    ${Nutrient.entries.joinToString(",\n                    ") { "${it.column} REAL" }},
                    -- Les teneurs completees par un modele, dans leurs propres
                    -- colonnes. **Jamais melees aux mesures** : un nouvel import de
                    -- la table de l'ANSES les ecraserait, ou pire les prendrait pour
                    -- des mesures. Six et non huit : on ne complete que ce que
                    -- l'application affiche.
                    ${ESTIMATED_NUTRIENTS.joinToString(",\n                    ") { "${it.column}_est REAL" }}
                )
                """.trimIndent(),
                // Les libelles, une ligne par aliment et par langue.
                """
                CREATE TABLE ciqual_name (
                    rowid INTEGER PRIMARY KEY,
                    code TEXT NOT NULL,
                    language TEXT NOT NULL,
                    name TEXT NOT NULL,
                    name_search TEXT NOT NULL,
                    -- Le titre court, quand un libelle en valait la peine. NULL
                    -- signifie « le libelle d'origine suffit », jamais « pas encore
                    -- traite » : la generation ne demande que les libelles longs.
                    short_name TEXT,
                    group_name TEXT,
                    -- Les noms courants : les noms sous lesquels on demande la
                    -- forme qu'on mange, normalises et separes par `|`. NULL sans
                    -- nom courant. Ils ne s'affichent jamais ; ils se pesent.
                    common_names TEXT
                )
                """.trimIndent(),
                // Un libelle par langue.
                "CREATE UNIQUE INDEX index_ciqual_name_code_language ON ciqual_name(code, language)",
                // Sans contenu (on n'attend qu'un `docid`), tokenizer `simple` :
                // name_search est deja de l'ASCII minuscule.
                """
                CREATE VIRTUAL TABLE ciqual_fts USING fts4(name_search, content="", tokenize=simple)
                """.trimIndent(),
                """
                CREATE TABLE ciqual_serving (
                    code TEXT NOT NULL,
                    language TEXT NOT NULL,
                    label TEXT NOT NULL,
                    grams REAL NOT NULL,
                    is_default INTEGER NOT NULL
                )
                """.trimIndent(),
                "CREATE INDEX index_ciqual_serving_code ON ciqual_serving(code, language)",
                // Pour le mode parcours, qui balaie par rayon.
                "CREATE INDEX index_ciqual_food_category ON ciqual_food(category)",
            )

        // Les colonnes de teneur et la liaison viennent de la meme liste.
        val INSERT_FOOD =
            buildString {
                append("INSERT INTO ciqual_food (rowid, code, category")
                Nutrient.entries.forEach { append(", ").append(it.column) }
                ESTIMATED_NUTRIENTS.forEach { append(", ").append(it.column).append("_est") }
                append(") VALUES (")
                append(
                    List(FOOD_FIXED_COLUMNS + Nutrient.entries.size + ESTIMATED_NUTRIENTS.size) { "?" }.joinToString(),
                )
                append(")")
            }

        const val INSERT_NAME =
            "INSERT INTO ciqual_name " +
                "(rowid, code, language, name, name_search, short_name, group_name, common_names) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?)"

        /** Entre deux noms courants. [SearchText] ne laisse jamais passer ce caractère. */
        const val COMMON_NAME_SEPARATOR = "|"

        const val INSERT_FTS = "INSERT INTO ciqual_fts (docid, name_search) VALUES (?, ?)"

        const val INSERT_SERVING =
            "INSERT INTO ciqual_serving (code, language, label, grams, is_default) VALUES (?, ?, ?, ?, ?)"
    }
}
