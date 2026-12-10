package app.hexavore.tooling.ciqual

import app.hexavore.domain.food.FoodCategory
import app.hexavore.domain.food.SearchText
import app.hexavore.domain.language.ContentLanguage
import app.hexavore.domain.nutrition.Macro
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager

/**
 * La base générée, éprouvée sur le fichier SQLite lui-même : la recherche sans accents, et
 * `null` jamais `0`.
 */
class CiqualDatabaseWriterTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `creme brulee trouve creme brulee`() {
        // « creme brulee » trouve « crème brûlée ».
        val results = write(CREME, POMME).use { it.search("creme brulee") }

        assertEquals(listOf("Crème brûlée"), results)
    }

    @Test
    fun `une saisie accentuee trouve la meme chose`() {
        val results = write(CREME, POMME).use { it.search("crème brûlée") }

        assertEquals(listOf("Crème brûlée"), results)
    }

    @Test
    fun `un mot du milieu suffit`() {
        // Un mot seul suffit.
        val results = write(CREME, POMME).use { it.search("brulee") }

        assertEquals(listOf("Crème brûlée"), results)
    }

    @Test
    fun `une valeur inconnue reste NULL et jamais zero`() {
        // L'inconnu reste `NULL` dans la colonne.
        write(POMME).use { connection ->
            assertNull(connection.nutrient("13039", Nutrient.FIBER))
            assertEquals(54.0, connection.nutrient("13039", Nutrient.KCAL))
        }
    }

    @Test
    fun `une teneur nulle reste zero, parce que c est une mesure`() {
        write(POMME).use { assertEquals(0.0, it.nutrient("13039", Nutrient.FAT)) }
    }

    @Test
    fun `l index designe la meme ligne que le catalogue`() {
        // Le docid de l'index et le rowid designent la meme fiche.
        write(CREME, POMME, THE).use { connection ->
            assertEquals(listOf("Thé infusé"), connection.search("the"))
            assertEquals(listOf("Pomme, chair et peau, crue"), connection.search("pomme"))
        }
    }

    @Test
    fun `les portions suivent leur aliment`() {
        val servings =
            listOf(
                ciqualServing("13039", "1 pomme moyenne", grams = 150.0, isDefault = true),
                ciqualServing("13039", "1 quartier", grams = 40.0, isDefault = false),
            )

        write(foods = listOf(POMME), servings = servings).use { connection ->
            val rows = connection.servings("13039")
            assertEquals(listOf("1 pomme moyenne" to true, "1 quartier" to false), rows)
        }
    }

    @Test
    fun `un aliment sans portion n en a aucune`() {
        write(POMME).use { assertTrue(it.servings("13039").isEmpty()) }
    }

    @Test
    fun `le rayon est ecrit sous le nom de l enumeration du domaine`() {
        // Le rayon s'ecrit par son nom.
        write(POMME, CREME).use { connection ->
            assertEquals("FRUITS", connection.category("13039"))
            assertEquals("PRODUITS_LAITIERS", connection.category("39213"))
        }
    }

    @Test
    fun `un aliment sans rayon garde une colonne nulle`() {
        // Sans rayon : `NULL`.
        write(THE).use { assertNull(it.category("18066"), "un the n'a aucun des huit rayons") }
    }

    @Test
    fun `le titre court est ecrit a cote du libelle, sans le remplacer`() {
        // Le titre court est une seconde colonne ; le libelle ne bouge pas.
        val titre = CiqualShortName("13039", "Pomme crue")

        write(foods = listOf(POMME), shortNames = listOf(titre)).use { connection ->
            assertEquals("Pomme crue", connection.shortName("13039"))
            assertEquals("Pomme, chair et peau, crue", connection.name("13039"))
        }
    }

    @Test
    fun `un aliment sans titre court garde une colonne nulle`() {
        // Sans titre court : `NULL`.
        write(POMME, CREME).use { assertNull(it.shortName("13039"), "aucun titre n'a ete ecrit pour elle") }
    }

    @Test
    fun `le titre court d un aliment ne deborde pas sur un autre`() {
        // Les titres sont lies par code.
        val titre = CiqualShortName("39213", "Creme brulee")

        write(foods = listOf(POMME, CREME), shortNames = listOf(titre)).use { connection ->
            assertEquals("Creme brulee", connection.shortName("39213"))
            assertNull(connection.shortName("13039"))
        }
    }

    @Test
    fun `une teneur completee va dans sa propre colonne, jamais dans celle de la mesure`() {
        // Les completions dans leurs propres colonnes.
        val completion = CiqualCompletion("13039", Macro.FIBER, 2.4)

        write(foods = listOf(POMME), completions = listOf(completion)).use { connection ->
            assertEquals(2.4, connection.estimatedNutrient("13039", Nutrient.FIBER))
            assertEquals(POMME[Nutrient.FIBER], connection.nutrient("13039", Nutrient.FIBER))
        }
    }

    @Test
    fun `sans completion, les colonnes d estimation restent nulles`() {
        // Sans completion : `NULL`.
        write(POMME, CREME).use { assertNull(it.estimatedNutrient("13039", Nutrient.KCAL)) }
    }

    @Test
    fun `la completion d un aliment ne deborde pas sur un autre`() {
        // Liees par code et par teneur.
        val completion = CiqualCompletion("39213", Macro.CALORIES, 300.0)

        write(foods = listOf(POMME, CREME), completions = listOf(completion)).use { connection ->
            assertEquals(300.0, connection.estimatedNutrient("39213", Nutrient.KCAL))
            assertNull(connection.estimatedNutrient("13039", Nutrient.KCAL))
        }
    }

    @Test
    fun `chaque completion va dans la colonne de sa propre teneur`() {
        // Chaque teneur dans sa colonne.
        val completions = listOf(
            CiqualCompletion("13039", Macro.CALORIES, 52.0),
            CiqualCompletion("13039", Macro.FIBER, 2.4),
        )

        write(foods = listOf(POMME), completions = completions).use { connection ->
            assertEquals(52.0, connection.estimatedNutrient("13039", Nutrient.KCAL))
            assertEquals(2.4, connection.estimatedNutrient("13039", Nutrient.FIBER))
            assertNull(connection.estimatedNutrient("13039", Nutrient.PROTEIN))
        }
    }

    @Test
    fun `le mode parcours rend les aliments d un rayon`() {
        // Une pastille, aucun mot : la requete ne passe pas par l'index plein texte.
        write(POMME, CREME, THE).use { connection ->
            assertEquals(listOf("Pomme, chair et peau, crue"), connection.browse("FRUITS"))
            assertTrue(connection.browse("SNACKS").isEmpty())
        }
    }

    // --- Outillage ------------------------------------------------------------

    // ===== Deux langues ========================================================

    @Test
    fun `une fiche porte une ligne par langue, et un seul jeu de teneurs`() {
        write(POMME).use { connection ->
            assertEquals("Pomme, chair et peau, crue", connection.name("13039", FR))
            assertEquals("Apple, flesh and skin, raw", connection.name("13039", EN))
            // Un seul jeu de teneurs pour les deux langues.
            assertEquals(1, connection.count("ciqual_food"))
            assertEquals(2, connection.count("ciqual_name"))
        }
    }

    @Test
    fun `un mot anglais ne trouve que la ligne anglaise`() {
        // La clause `language` filtre l'index commun.
        write(POMME, CREME).use { connection ->
            assertEquals(listOf("Apple, flesh and skin, raw"), connection.search("apple", EN))
            assertTrue(connection.search("apple", FR).isEmpty(), "aucune ligne francaise ne dit apple")
            assertEquals(listOf("Pomme, chair et peau, crue"), connection.search("pomme", FR))
            assertTrue(connection.search("pomme", EN).isEmpty(), "aucune ligne anglaise ne dit pomme")
        }
    }

    @Test
    fun `le rayon vaut pour les deux langues, le parcours le rend dans chacune`() {
        write(POMME).use { connection ->
            assertEquals(listOf("Pomme, chair et peau, crue"), connection.browse("FRUITS", FR))
            assertEquals(listOf("Apple, flesh and skin, raw"), connection.browse("FRUITS", EN))
        }
    }

    @Test
    fun `une portion a un poids et deux libelles`() {
        val portions = listOf(
            ciqualServing("13039", "1 pomme moyenne", grams = 150.0, isDefault = true, englishLabel = "1 medium apple"),
        )

        write(foods = listOf(POMME), servings = portions).use { connection ->
            assertEquals(listOf("1 pomme moyenne" to true), connection.servings("13039", FR))
            assertEquals(listOf("1 medium apple" to true), connection.servings("13039", EN))
        }
    }

    @Test
    fun `un titre court ecrit en francais ne s attache pas a la ligne anglaise`() {
        // Les titres courts ne valent que pour leur langue.
        val titres = listOf(CiqualShortName("13039", "Pomme crue"))

        write(foods = listOf(POMME), shortNames = titres).use { connection ->
            assertEquals("Pomme crue", connection.shortName("13039", FR))
            assertNull(connection.shortName("13039", EN), "aucun titre anglais n'a ete ecrit")
        }
    }

    @Test
    fun `le rayon de l ANSES est traduit avec le libelle`() {
        write(POMME).use { connection ->
            assertEquals("fruits", connection.groupName("13039", FR))
            assertEquals("fruits", connection.groupName("13039", EN))
        }
    }

    // --- Les noms courants ----------------------------------------------

    @Test
    fun `les noms courants sont ecrits normalises dans leur colonne`() {
        val noms = listOf(CiqualCommonName("18066", "the"), CiqualCommonName("18066", "the infuse chaud"))

        write(foods = listOf(THE, POMME), commonNames = noms).use { connection ->
            assertEquals("the|the infuse chaud", connection.commonNames("18066"))
            assertNull(connection.commonNames("13039"), "sans nom courant, la colonne reste nulle")
            assertEquals("Thé infusé", connection.name("18066"), "le libelle ne bouge pas")
        }
    }

    @Test
    fun `un nom courant trouve sa fiche meme absent du libelle`() {
        // Le nom courant entre dans l'index.
        val noms = listOf(CiqualCommonName("18066", "the infuse chaud"))

        write(foods = listOf(THE, POMME), commonNames = noms).use { connection ->
            assertEquals(listOf("Thé infusé"), connection.search("chaud"))
            assertEquals(listOf("Thé infusé"), connection.search("infusé"), "le libelle reste indexe")
        }
    }

    @Test
    fun `un nom courant francais ne s attache pas a la ligne anglaise`() {
        // Chaque langue a ses noms courants.
        val noms = mapOf(ContentLanguage.FRENCH to listOf(CiqualCommonName("13039", "pomme a croquer")))

        write(foods = listOf(POMME), commonNamesByLanguage = noms).use { connection ->
            assertEquals("pomme a croquer", connection.commonNames("13039", FR))
            assertNull(connection.commonNames("13039", EN))
            assertTrue(connection.search("croquer", EN).isEmpty(), "l index anglais ne connait pas ce nom")
        }
    }

    private fun Connection.count(table: String): Int =
        prepareStatement("SELECT COUNT(*) FROM $table").use { statement ->
            statement.executeQuery().use { rows ->
                rows.next()
                rows.getInt(1)
            }
        }

    private fun write(vararg foods: CiqualFood): Connection = write(foods.toList(), emptyList())

    private fun write(
        foods: List<CiqualFood>,
        servings: List<CiqualServing> = emptyList(),
        shortNames: List<CiqualShortName> = emptyList(),
        completions: List<CiqualCompletion> = emptyList(),
        commonNames: List<CiqualCommonName> = emptyList(),
        commonNamesByLanguage: Map<ContentLanguage, List<CiqualCommonName>> = mapOf(FR to commonNames),
    ): Connection {
        val file = File(directory.toFile(), "ciqual.db")
        // Les titres courts du francais.
        CiqualDatabaseWriter(file).write(
            foods,
            servings,
            mapOf(ContentLanguage.FRENCH to shortNames),
            completions,
            commonNamesByLanguage,
        )
        return DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}")
    }

    /** La recherche dans une langue (l'index est commun). */
    private fun Connection.search(query: String, language: ContentLanguage = FR): List<String> {
        val sql =
            """
            SELECT n.name FROM ciqual_fts x JOIN ciqual_name n ON n.rowid = x.docid
            WHERE x.name_search MATCH ? AND n.language = ? ORDER BY n.code
            """.trimIndent()
        return prepareStatement(sql).use { statement ->
            statement.setString(1, SearchText.normalise(query))
            statement.setString(2, language.tag)
            statement.executeQuery().use { rows ->
                generateSequence { rows.takeIf { it.next() }?.getString(1) }.toList()
            }
        }
    }

    private fun Connection.nutrient(code: String, nutrient: Nutrient): Double? =
        prepareStatement("SELECT ${nutrient.column} FROM ciqual_food WHERE code = ?").use { statement ->
            statement.setString(1, code)
            statement.executeQuery().use { rows ->
                rows.next()
                rows.getDouble(1).takeUnless { rows.wasNull() }
            }
        }

    /** La teneur **completee**, lue dans la colonne qui lui est propre. */
    private fun Connection.estimatedNutrient(code: String, nutrient: Nutrient): Double? =
        prepareStatement("SELECT ${nutrient.column}_est FROM ciqual_food WHERE code = ?").use { statement ->
            statement.setString(1, code)
            statement.executeQuery().use { rows ->
                rows.next()
                rows.getDouble(1).takeUnless { rows.wasNull() }
            }
        }

    /** Le rayon ne depend d'aucune langue : il reste sur `ciqual_food`. */
    private fun Connection.category(code: String): String? =
        prepareStatement("SELECT category FROM ciqual_food WHERE code = ?").use { statement ->
            statement.setString(1, code)
            statement.executeQuery().use { rows ->
                rows.next()
                rows.getString(1)
            }
        }

    private fun Connection.shortName(code: String, language: ContentLanguage = FR): String? =
        localisedColumn("short_name", code, language)

    private fun Connection.commonNames(code: String, language: ContentLanguage = FR): String? =
        localisedColumn("common_names", code, language)

    private fun Connection.name(code: String, language: ContentLanguage = FR): String? =
        localisedColumn("name", code, language)

    private fun Connection.groupName(code: String, language: ContentLanguage = FR): String? =
        localisedColumn("group_name", code, language)

    private fun Connection.localisedColumn(column: String, code: String, language: ContentLanguage): String? =
        prepareStatement("SELECT $column FROM ciqual_name WHERE code = ? AND language = ?").use { statement ->
            statement.setString(1, code)
            statement.setString(2, language.tag)
            statement.executeQuery().use { rows ->
                rows.next()
                rows.getString(1)
            }
        }

    private fun Connection.browse(category: String, language: ContentLanguage = FR): List<String> {
        val sql =
            """
            SELECT n.name FROM ciqual_name n JOIN ciqual_food f ON f.code = n.code
            WHERE f.category = ? AND n.language = ? ORDER BY n.code
            """.trimIndent()
        return prepareStatement(sql).use { statement ->
            statement.setString(1, category)
            statement.setString(2, language.tag)
            statement.executeQuery().use { rows ->
                generateSequence { rows.takeIf { it.next() }?.getString(1) }.toList()
            }
        }
    }

    private fun Connection.servings(code: String, language: ContentLanguage = FR): List<Pair<String, Boolean>> =
        prepareStatement(
            "SELECT label, is_default FROM ciqual_serving WHERE code = ? AND language = ? ORDER BY rowid",
        ).use { statement ->
            statement.setString(1, code)
            statement.setString(2, language.tag)
            statement.executeQuery().use { rows ->
                generateSequence { rows.takeIf { it.next() }?.let { it.getString(1) to (it.getInt(2) == 1) } }.toList()
            }
        }

    private companion object {
        /** Les deux langues du catalogue, nommees court : ces cas les citent beaucoup. */
        val FR = ContentLanguage.FRENCH
        val EN = ContentLanguage.ENGLISH

        val POMME =
            ciqualFood(
                code = "13039",
                name = "Pomme, chair et peau, crue",
                englishName = "Apple, flesh and skin, raw",
                groupName = "fruits",
                englishGroupName = "fruits",
                category = FoodCategory.FRUITS,
                // Pas de fibres : inconnues. Lipides : zero mesure.
                nutrients = mapOf(Nutrient.KCAL to 54.0, Nutrient.FAT to 0.0),
            )

        val CREME =
            ciqualFood(
                code = "39213",
                name = "Crème brûlée",
                groupName = "desserts",
                category = FoodCategory.PRODUITS_LAITIERS,
                nutrients = mapOf(Nutrient.KCAL to 269.0),
            )

        /** Sans rayon : toutes les fiches n'en ont pas, et la colonne doit rester nulle. */
        val THE =
            ciqualFood(
                code = "18066",
                name = "Thé infusé",
                groupName = "boissons",
                category = null,
                nutrients = mapOf(Nutrient.KCAL to 1.0),
            )
    }
}
