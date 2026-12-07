package app.hexavore.tooling.ciqual

import app.hexavore.domain.language.ContentLanguage
import java.io.File

/**
 * Les portions usuelles, écrites à la main (CIQUAL ne donne que des valeurs pour 100 g).
 * L'endroit où contribuer sans Kotlin, d'où la sévérité : une ligne mal formée arrête
 * l'import. L'en-tête suit [ContentLanguage] : une langue sans colonne invalide le fichier.
 */
internal object ServingsCsv {
    /** Les colonnes communes, puis un libellé par langue, ajoutée au bout. */
    private val HEADER =
        (listOf("code_ciqual", "grammes", "par_defaut") + ContentLanguage.entries.map { "libelle_${it.tag}" })
            .joinToString(",")

    private const val SHARED_COLUMNS = 3

    private val COLUMNS = SHARED_COLUMNS + ContentLanguage.entries.size

    fun read(file: File, knownCodes: Set<String>): List<CiqualServing> {
        val lines =
            file
                .readLines()
                .map(String::trim)
                .withIndex()
                .filter { (_, line) -> line.isNotEmpty() && !line.startsWith("#") }

        val header = lines.firstOrNull() ?: error("${file.name} est vide.")
        check(header.value == HEADER) {
            "${file.name}:${header.index + 1} : en-tete attendu [$HEADER], lu [${header.value}]."
        }

        val servings = lines.drop(1).map { (index, line) -> parse(file, index + 1, line, knownCodes) }
        rejectDuplicateDefaults(file, servings)
        return servings
    }

    private fun parse(file: File, lineNumber: Int, line: String, knownCodes: Set<String>): CiqualServing {
        val fields = line.split(',').map(String::trim)
        check(fields.size == COLUMNS) { "${file.name}:$lineNumber : $COLUMNS colonnes attendues, ${fields.size} lues." }

        val (code, grams, byDefault) = fields
        val labels = ContentLanguage.entries.withIndex().associate { (offset, language) ->
            language to fields[SHARED_COLUMNS + offset]
        }

        check(code in knownCodes) { "${file.name}:$lineNumber : le code CIQUAL $code n'existe pas dans la table." }
        // Chaque langue nommee dans le message.
        labels.forEach { (language, label) ->
            check(label.isNotBlank()) { "${file.name}:$lineNumber : libelle vide en ${language.tag}." }
        }

        val weight = grams.toDoubleOrNull()
        check(weight != null && weight > 0) { "${file.name}:$lineNumber : poids illisible ou nul [$grams]." }
        check(byDefault == "true" || byDefault == "false") {
            "${file.name}:$lineNumber : par_defaut vaut [$byDefault], attendu true ou false."
        }

        return CiqualServing(code = code, labels = labels, grams = weight, isDefault = byDefault == "true")
    }

    /** Une portion par défaut au plus. */
    private fun rejectDuplicateDefaults(file: File, servings: List<CiqualServing>) {
        val offenders =
            servings
                .filter { it.isDefault }
                .groupBy { it.code }
                .filterValues { it.size > 1 }
                .map { (code, duplicates) ->
                    "  $code : ${duplicates.joinToString { it.label(ContentLanguage.FRENCH) }}"
                }

        check(offenders.isEmpty()) {
            "${file.name} : plusieurs portions par defaut pour un meme aliment.\n" + offenders.joinToString("\n")
        }
    }
}
