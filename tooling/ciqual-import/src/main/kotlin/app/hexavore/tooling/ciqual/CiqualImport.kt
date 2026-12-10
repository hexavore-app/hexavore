package app.hexavore.tooling.ciqual

import app.hexavore.domain.food.FoodCategory
import app.hexavore.domain.language.ContentLanguage
import java.io.File
import java.security.MessageDigest

/**
 * La tache `importCiqual` : le XML de l'ANSES vers `assets/ciqual.db`, lancee a la main
 * quand l'ANSES publie. La base est versionnee. Sortie en ASCII : une console Windows n'est
 * pas en UTF-8.
 */
fun main(args: Array<String>) {
    val paths = CatalogueFiles.of(args)

    verifyChecksum(paths.archive, paths.checksums)

    val table = CiqualArchive(paths.archive).use { CiqualReader(it).read() }
    failOnUnrecognisedValues(table.unrecognised)

    val portions = ServingsCsv.read(paths.servings, table.foods.map { it.code }.toSet())
    // Les titres courts de chaque langue, valides contre les libelles de leur langue.
    val titles = ContentLanguage.entries.associateWith { language ->
        ShortNamesCsv.read(
            paths.shortNames(language),
            table.foods.associate { it.code to it.label(language).name },
        )
    }
    // Les noms courants, valides de meme.
    val commonNames = ContentLanguage.entries.associateWith { language ->
        CommonNamesCsv.read(
            paths.commonNames(language),
            table.foods.associate { it.code to it.label(language).name },
        )
    }
    // Une completion doit viser un trou qui existe encore.
    val completions = CompletionsCsv.read(paths.completions, table.foods.associateBy { it.code })
    CiqualDatabaseWriter(paths.output).write(table.foods, portions, titles, completions, commonNames)

    report(table.foods, portions, titles, completions, paths.output)
    reportCommonNames(commonNames)
}

/** Le dossier du catalogue et les noms de ses fichiers : Gradle ne connait que le dossier. */
internal data class CatalogueFiles(val directory: File, val output: File) {
    val archive: File get() = directory.resolve(ARCHIVE)

    val servings: File get() = directory.resolve("servings.csv")

    val completions: File get() = directory.resolve("completions.csv")

    val checksums: File get() = directory.resolve("SOURCE.sha256")

    /** Les titres courts d'une langue. Le fichier peut manquer. */
    fun shortNames(language: ContentLanguage): File = directory.resolve("short-names-${language.tag}.csv")

    /** Les noms courants d'une langue. */
    fun commonNames(language: ContentLanguage): File = directory.resolve("common-names-${language.tag}.csv")

    companion object {
        /** L'archive de l'ANSES, nommee : deux archives laisseraient le choix au hasard. */
        const val ARCHIVE = "ciqual-2025-11-03-xml.zip"

        fun of(args: Array<String>): CatalogueFiles {
            require(args.size == ARGUMENT_COUNT) { "Usage : importCiqual <dossier ciqual> <sortie.db>" }
            return CatalogueFiles(directory = File(args[0]), output = File(args[1]))
        }

        private const val ARGUMENT_COUNT = 2
    }
}

/**
 * L'empreinte de la source, pas de la base : SQLite n'est pas reproductible octet pour
 * octet.
 */
private fun verifyChecksum(archive: File, checksums: File) {
    val expected =
        checksums
            .readLines()
            .map(String::trim)
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .firstNotNullOfOrNull { line ->
                line.split(Regex("\\s+")).takeIf { it.size == 2 && it[1] == archive.name }?.first()
            }
            ?: error("Aucune empreinte pour ${archive.name} dans ${checksums.name}.")

    val actual = MessageDigest.getInstance("SHA-256").digest(archive.readBytes()).joinToString("") { "%02x".format(it) }

    check(actual == expected) {
        """
        |L'archive CIQUAL ne porte pas l'empreinte attendue.
        |  fichier : ${archive.absolutePath}
        |  attendu : $expected
        |  lu      : $actual
        |
        |Soit l'archive est corrompue, soit elle a ete remplacee par une autre
        |edition. Dans le second cas, mettre a jour ${checksums.name} apres avoir
        |verifie les empreintes des membres contre un telechargement neuf.
        """.trimMargin()
    }
}

/** Une ecriture inconnue arrete l'import : ni zero ni inconnu. */
private fun failOnUnrecognisedValues(unrecognised: List<UnrecognisedValue>) {
    if (unrecognised.isEmpty()) return

    val shown = unrecognised.take(SHOWN_SAMPLES)
    error(
        buildString {
            appendLine("${unrecognised.size} teneur(s) CIQUAL d'une ecriture inconnue.")
            appendLine()
            shown.forEach { appendLine("  $it") }
            if (unrecognised.size > shown.size) appendLine("  ... et ${unrecognised.size - shown.size} autre(s).")
            appendLine()
            appendLine("L'import s'arrete au lieu de deviner. Une valeur inconnue traitee")
            appendLine("comme un zero fausse des mois de journal en silence, et traitee comme")
            appendLine("une absence efface une donnee qui existait.")
            appendLine()
            append("Ajouter la convention a CiqualValueParser, avec son cas de test.")
        },
    )
}

private const val SHOWN_SAMPLES = 20

private fun report(
    foods: List<CiqualFood>,
    servings: List<CiqualServing>,
    titles: Map<ContentLanguage, List<CiqualShortName>>,
    completions: List<CiqualCompletion>,
    output: File,
) {
    val missing = Nutrient.entries.associateWith { nutrient -> foods.count { it[nutrient] == null } }

    println("ciqual.db ecrite : ${output.absolutePath}")
    println("  ${foods.size} aliments, ${servings.size} portions, ${output.length() / KILOBYTE} Ko")
    println("  langues : ${ContentLanguage.entries.joinToString { it.tag }}")
    reportShortNames(foods, titles)
    println("  valeurs inconnues, par colonne (NULL, jamais zero) :")
    val completed = completions.groupingBy { it.macro.nutrient }.eachCount()
    missing.forEach { (nutrient, count) ->
        // Le complete se lit a cote du trou.
        val estimated = completed[nutrient]?.let { " (dont $it completees)" }.orEmpty()
        println("    ${nutrient.column.padEnd(NUTRIENT_COLUMN_WIDTH)} $count / ${foods.size}$estimated")
    }
    reportCategories(foods)
}

/** Les titres courts par langue ; le second chiffre compte les libelles longs sans titre. */
private fun reportShortNames(foods: List<CiqualFood>, titles: Map<ContentLanguage, List<CiqualShortName>>) {
    ContentLanguage.entries.forEach { language ->
        val written = titles[language].orEmpty()
        val worth = foods.count { it.label(language).name.length > ShortNamesCsv.WORTH_SHORTENING }
        println("  ${language.tag} : ${written.size} titres courts, sur $worth libelles qui en valent la peine")
        reportAmbiguousTitles(language, written)
    }
}

/** Deux fiches sous le meme titre court : un avertissement, a corriger dans le CSV. */
private fun reportAmbiguousTitles(language: ContentLanguage, titles: List<CiqualShortName>) {
    val collisions = titles.groupBy { it.shortName.lowercase() }.filterValues { it.size > 1 }
    if (collisions.isEmpty()) return

    println("    ${collisions.size} titre(s) court(s) porte(s) par plusieurs fiches :")
    collisions.entries.take(SHOWN_SAMPLES).forEach { (title, duplicates) ->
        println("      $title : ${duplicates.joinToString { it.code }}")
    }
    if (collisions.size > SHOWN_SAMPLES) println("      ... et ${collisions.size - SHOWN_SAMPLES} autre(s).")
    println("      A departager dans short-names-${language.tag}.csv : une liste ne les distinguera pas.")
}

/** Les noms courants par langue, et le nombre de fiches couvertes. */
private fun reportCommonNames(commonNames: Map<ContentLanguage, List<CiqualCommonName>>) {
    ContentLanguage.entries.forEach { language ->
        val names = commonNames[language].orEmpty()
        val foods = names.map { it.code }.toSet().size
        println("  ${language.tag} : ${names.size} noms courants, sur $foods fiches")
    }
}

/** Le decompte par rayon, pour voir un arbitrage qui derape. */
private fun reportCategories(foods: List<CiqualFood>) {
    val byCategory = foods.groupingBy { it.category }.eachCount()
    println("  rayons du bandeau de recherche (table version ${CiqualCategories.VERSION}) :")
    FoodCategory.entries.forEach {
        println("    ${it.name.padEnd(CATEGORY_COLUMN_WIDTH)} ${byCategory[it] ?: 0}")
    }
    println("    ${"(sans rayon)".padEnd(CATEGORY_COLUMN_WIDTH)} ${byCategory[null] ?: 0}")
}

private const val KILOBYTE = 1024
private const val NUTRIENT_COLUMN_WIDTH = 18
private const val CATEGORY_COLUMN_WIDTH = 20
