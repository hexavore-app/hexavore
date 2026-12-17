package app.hexavore.core.database.ciqual

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import java.io.File

/** Une ligne de `ciqual_food`, telle qu'elle est stockée. `null` signifie inconnu. */
data class CiqualFoodRow(
    val code: String,
    val name: String,
    /** Le titre court, ou `null` quand le libellé se lit bien tel quel ([name] sert alors). */
    val shortName: String?,
    val groupName: String?,
    /**
     * Les noms courants, normalisés (« riz » pour le riz cuit), le plus souvent vides.
     * Pesés par le classement, jamais affichés.
     */
    val commonNames: Set<String> = emptySet(),
    /** Le rayon du bandeau, sous le nom de l'énumération du domaine. `null` s'il n'en a pas. */
    val category: String?,
    val kcal100: Double?,
    val protein100: Double?,
    val carb100: Double?,
    val sugar100: Double?,
    val fat100: Double?,
    val fiber100: Double?,
    val saturatedFat100: Double?,
    val salt100: Double?,
    /**
     * Les teneurs complétées par un modèle, à part des mesures : le domaine choisit et
     * retient laquelle a servi. Les six compteurs affichés seulement.
     */
    val estimated: CiqualEstimates = CiqualEstimates(),
)

/** Les six teneurs comblées par un modèle. `null` veut dire « rien de complété », pas zéro. */
data class CiqualEstimates(
    val kcal100: Double? = null,
    val protein100: Double? = null,
    val carb100: Double? = null,
    val sugar100: Double? = null,
    val fat100: Double? = null,
    val fiber100: Double? = null,
)

/** Une portion usuelle de `ciqual_serving`. */
data class CiqualServingRow(val label: String, val grams: Double, val isDefault: Boolean)

/**
 * Ce que la table sait d'une fiche copiée au catalogue : libellé, rayon, titre court. Relus
 * par code parce que la copie figerait la langue et les corrections du jour de la copie.
 */
data class CiqualAnnotations(
    val name: String,
    val category: String?,
    val shortName: String?,
    /** Relus par code, comme le titre court. */
    val commonNames: Set<String> = emptySet(),
)

/**
 * La table de l'ANSES, embarquée en lecture seule.
 *
 * Pas de Room : la base est produite par `:tooling:ciqual-import`, jamais migrée, remplacée
 * en bloc. L'asset (compressé) est copié une fois dans un fichier qui porte [EDITION] et
 * [REVISION] dans son nom : une nouvelle table refait la copie et retire les anciennes.
 */
class CiqualDatabase(private val context: Context) {
    private val database: SQLiteDatabase by lazy { open() }

    /**
     * Tous les aliments dont le nom contient tous les mots de [normalisedQuery] (déjà
     * normalisée comme l'index), filtrés aux rayons de [categories]. Une requête vide ne
     * rend rien : feuilleter un rayon, c'est [browse].
     *
     * **Sans borne** : couper avant le classement du domaine laisserait l'ordre de l'index
     * choisir (« Pain (aliment moyen) » arrivait 25ᵉ sur 81). Le pire cas, un préfixe de
     * deux lettres, rend environ mille lignes en quelques millisecondes.
     */
    fun search(
        normalisedQuery: String,
        categories: Set<String>,
        /** L'étiquette de langue (`fr`, `en`) : ce module ne connaît pas `:domain`. */
        language: String,
    ): List<CiqualFoodRow> {
        if (normalisedQuery.isBlank()) return emptyList()

        val arguments = buildList {
            // Chaque mot est un prefixe : la recherche rend quelque chose pendant qu'on
            // ecrit.
            add(normalisedQuery.split(' ').filter { it.isNotBlank() }.joinToString(" ") { "$it*" })
            // Apres le MATCH, dans l'ordre des `?`. L'index plein texte est commun aux
            // langues : cette clause ecarte l'autre.
            add(language)
            addAll(categories)
        }

        return database.rawQuery(searchSql(categories.placeholders()), arguments.toTypedArray())
            .use { cursor -> cursor.map { it.toFoodRow() } }
    }

    /**
     * Les aliments des rayons de [categories], sans mot. Bornés à [limit] après tri par nom
     * court, comme le classement du domaine. Sans rayon, rien.
     *
     * @param language l'étiquette de la langue, comme pour [search].
     */
    fun browse(categories: Set<String>, limit: Int, language: String): List<CiqualFoodRow> {
        if (categories.isEmpty()) return emptyList()

        val arguments = buildList {
            add(language)
            addAll(categories)
            add(limit.toString())
        }

        return database.rawQuery(browseSql(categories.placeholders()), arguments.toTypedArray())
            .use { cursor -> cursor.map { it.toFoodRow() } }
    }

    /** Une fiche par son code CIQUAL, dans une langue. */
    fun byCode(code: String, language: String): CiqualFoodRow? =
        database.rawQuery(BY_CODE_SQL, arrayOf(code, language)).use { cursor ->
            cursor.map { it.toFoodRow() }.firstOrNull()
        }

    /**
     * Rayon, titre court et libellé de plusieurs fiches, en une requête. Propriétés de la
     * **référence**, relues par code (contrairement aux six valeurs, que le journal fige).
     */
    fun annotationsOf(codes: Collection<String>, language: String): Map<String, CiqualAnnotations> {
        if (codes.isEmpty()) return emptyMap()
        val distinct = codes.distinct()
        val sql =
            """
            SELECT n.code, n.name, f.category, n.short_name, n.common_names
            FROM ciqual_name n
            JOIN ciqual_food f ON f.code = n.code
            WHERE n.language = ? AND n.code IN (${distinct.joinToString { "?" }})
            """

        return database.rawQuery(sql, (listOf(language) + distinct).toTypedArray()).use { cursor ->
            cursor.map { it.toAnnotatedCode() }.toMap()
        }
    }

    /** Les portions usuelles d'un aliment. Vide s'il n'en a aucune : il proposera 100 g. */
    fun servings(code: String, language: String): List<CiqualServingRow> =
        database.rawQuery(SERVINGS_SQL, arrayOf(code, language)).use { cursor ->
            cursor.map {
                CiqualServingRow(
                    label = it.getString(0),
                    grams = it.getDouble(1),
                    isDefault = it.getInt(2) == 1,
                )
            }
        }

    /**
     * Ouvre la copie, et la refait si elle est vide. Exister ne suffit pas : un fichier de
     * zéro octet s'ouvre comme une base vide (vu sous Android 11 après un plantage pendant
     * la première copie).
     */
    private fun open(): SQLiteDatabase {
        val target = File(context.filesDir, FILE_NAME)
        if (target.length() == 0L) copyFromAssets(target)
        return SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READONLY)
    }

    private fun copyFromAssets(target: File) {
        // Fichier temporaire puis renommage : une copie interrompue ne passe pas pour
        // valide.
        val partial = File(target.parentFile, "$FILE_NAME.partial")
        context.assets.open(ASSET_NAME).use { input -> partial.outputStream().use(input::copyTo) }
        // Effacer d'abord : `renameTo` ne recouvre pas toujours une destination existante.
        target.delete()
        check(partial.renameTo(target)) { "Copie de $ASSET_NAME impossible vers ${target.path}" }
        retireOlderEditions(target)
    }

    private fun retireOlderEditions(current: File) {
        current.parentFile
            ?.listFiles { file -> file.name.startsWith(FILE_PREFIX) && file != current }
            ?.forEach { it.delete() }
    }

    internal companion object {
        const val ASSET_NAME = "ciqual.db"

        /**
         * L'édition de la table, à changer avec l'archive de `tooling/ciqual/`. Déclenche
         * la recopie.
         */
        const val EDITION = "2025-11-03"

        /**
         * La révision du **contenu** de la base copiée, indépendante de l'édition. Sans
         * elle, un appareil installé garde sa copie, et seule une installation fraîche voit
         * le changement.
         *
         * À incrémenter quand `CiqualDatabaseWriter.SCHEMA` change, quand
         * `CiqualCategories` réarbitre un rayon, quand une langue s'ajoute, ou quand
         * `short-names-<langue>.csv`, `common-names-<langue>.csv`, `servings.csv` ou
         * `completions.csv` change.
         */
        const val REVISION = 10
        const val FILE_PREFIX = "ciqual-"

        /** Le nom de la copie : le test de la recopie le lit, il suit donc les révisions. */
        internal const val FILE_NAME = "$FILE_PREFIX$EDITION-r$REVISION.db"

        /**
         * Les libellés viennent de `ciqual_name` (par langue), les teneurs et le rayon de
         * `ciqual_food` : une langue de plus n'ajoute que des lignes.
         */
        const val SELECT_COLUMNS =
            """
            SELECT n.code, n.name, n.short_name, n.group_name, n.common_names, f.category,
                   f.kcal_100, f.protein_100, f.carb_100, f.sugar_100, f.fat_100,
                   f.fiber_100, f.saturated_fat_100, f.salt_100,
                   f.kcal_100_est, f.protein_100_est, f.carb_100_est, f.sugar_100_est,
                   f.fat_100_est, f.fiber_100_est
            """

        /** La clause de rayon, liée par `?`, jamais concaténée. */
        fun Set<String>.placeholders(): String = if (isEmpty()) "" else " AND f.category IN (${joinToString { "?" }})"

        /** La recherche par mots, **sans `LIMIT`** : voir [search]. */
        fun searchSql(filter: String) =
            """
            $SELECT_COLUMNS
            FROM ciqual_fts
            JOIN ciqual_name n ON n.rowid = ciqual_fts.docid
            JOIN ciqual_food f ON f.code = n.code
            WHERE ciqual_fts MATCH ? AND n.language = ?$filter
            """

        /**
         * Le mode parcours, trié par `name_search` : sans tri, le rayon paraîtrait toujours
         * avec les mêmes premières lignes.
         */
        fun browseSql(filter: String) =
            """
            $SELECT_COLUMNS
            FROM ciqual_name n
            JOIN ciqual_food f ON f.code = n.code
            WHERE n.language = ?$filter
            ORDER BY LENGTH(n.name_search), n.name_search
            LIMIT ?
            """

        const val BY_CODE_SQL =
            """
            $SELECT_COLUMNS
            FROM ciqual_name n
            JOIN ciqual_food f ON f.code = n.code
            WHERE n.code = ? AND n.language = ?
            """

        const val SERVINGS_SQL =
            "SELECT label, grams, is_default FROM ciqual_serving WHERE code = ? AND language = ? ORDER BY rowid"
    }
}

/** Parcourt un curseur et le referme, ce qu'aucune API d'Android ne fait pour nous. */
private fun <T> Cursor.map(transform: (Cursor) -> T): List<T> =
    generateSequence { takeIf { it.moveToNext() } }.map(transform).toList()

/** Le rang est compte, comme dans [toFoodRow] : une colonne inseree ne decale rien. */
private fun Cursor.toAnnotatedCode(): Pair<String, CiqualAnnotations> {
    var column = 0
    return getString(column++) to
        CiqualAnnotations(
            name = getString(column++),
            category = optionalString(column++),
            shortName = optionalString(column++),
            commonNames = commonNames(column),
        )
}

private fun Cursor.toFoodRow(): CiqualFoodRow {
    var column = 0
    return CiqualFoodRow(
        code = getString(column++),
        name = getString(column++),
        shortName = optionalString(column++),
        groupName = optionalString(column++),
        commonNames = commonNames(column++),
        category = optionalString(column++),
        kcal100 = optionalDouble(column++),
        protein100 = optionalDouble(column++),
        carb100 = optionalDouble(column++),
        sugar100 = optionalDouble(column++),
        fat100 = optionalDouble(column++),
        fiber100 = optionalDouble(column++),
        saturatedFat100 = optionalDouble(column++),
        salt100 = optionalDouble(column++),
        // Les six colonnes de completion, lues a part des mesures.
        estimated = CiqualEstimates(
            kcal100 = optionalDouble(column++),
            protein100 = optionalDouble(column++),
            carb100 = optionalDouble(column++),
            sugar100 = optionalDouble(column++),
            fat100 = optionalDouble(column++),
            fiber100 = optionalDouble(column),
        ),
    )
}

/** `getDouble` rend `0.0` sur une colonne nulle : inconnu deviendrait zéro. */
private fun Cursor.optionalDouble(column: Int): Double? = if (isNull(column)) null else getDouble(column)

private fun Cursor.optionalString(column: Int): String? = if (isNull(column)) null else getString(column)

/**
 * Les noms courants, normalisés et séparés par `|` (absent d'un nom normalisé). `NULL` :
 * aucun.
 */
private fun Cursor.commonNames(column: Int): Set<String> =
    optionalString(column)?.split('|')?.filterTo(mutableSetOf(), String::isNotEmpty).orEmpty()
