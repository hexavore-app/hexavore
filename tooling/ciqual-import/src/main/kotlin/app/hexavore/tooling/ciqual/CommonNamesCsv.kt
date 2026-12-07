package app.hexavore.tooling.ciqual

import app.hexavore.domain.food.SearchText
import java.io.File

/** Un nom courant, normalisé par [SearchText] à la lecture ; le fichier garde ses accents. */
internal data class CiqualCommonName(val code: String, val name: String)

/**
 * Les noms courants, écrits à la main : ils disent quelle fiche est la forme qu'on mange
 * (« riz » pour le riz cuit). Indexés avec le libellé, pesés par le même score. L'import
 * s'arrête sur un code inconnu, un nom vide, un nom donné deux fois, ou égal au libellé
 * d'une fiche.
 */
internal object CommonNamesCsv {
    private const val HEADER = "code_ciqual,nom_courant"

    /**
     * Un fichier absent ou vide rend une liste vide.
     *
     * @param labels les libellés de la langue du fichier, par code.
     */
    fun read(file: File, labels: Map<String, String>): List<CiqualCommonName> {
        val lines =
            file
                .takeIf(File::exists)
                ?.readLines()
                .orEmpty()
                .map(String::trim)
                .withIndex()
                .filter { (_, line) -> line.isNotEmpty() && !line.startsWith("#") }

        val header = lines.firstOrNull() ?: return emptyList()
        check(header.value == HEADER) {
            "${file.name}:${header.index + 1} : en-tete attendu [$HEADER], lu [${header.value}]."
        }

        val reader = Reader(file, labels)
        return lines.drop(1).map { (index, line) -> reader.parse(index + 1, line) }
    }

    /** La lecture ligne à ligne, qui nomme la ligne d'origine d'un doublon. */
    private class Reader(private val file: File, private val labels: Map<String, String>) {
        /**
         * Les libellés normalisés et leurs codes : deux fiches peuvent ne différer que par
         * la ponctuation.
         */
        private val codesByLabel: Map<String, List<String>> =
            labels.entries.groupBy({ SearchText.normalise(it.value) }, { it.key })

        /** Les noms déjà lus, et la ligne qui les a donnés. */
        private val seen = mutableMapOf<String, Pair<Int, String>>()

        fun parse(lineNumber: Int, line: String): CiqualCommonName {
            val where = "${file.name}:$lineNumber"
            // Sur la premiere virgule : un nom peut en contenir une.
            val separator = line.indexOf(',')
            check(separator > 0) { "$where : 2 colonnes attendues, separateur introuvable." }

            val code = line.take(separator).trim()
            val raw = line.drop(separator + 1).trim()
            val name = SearchText.normalise(raw)

            check(code in labels) { "$where : le code CIQUAL $code n'existe pas dans la table." }
            check(name.isNotEmpty()) { "$where : nom courant vide [$raw]." }
            rejectRepeated(where, code, name)
            rejectLabel(where, code, name)

            seen[name] = lineNumber to code
            return CiqualCommonName(code = code, name = name)
        }

        private fun rejectRepeated(where: String, code: String, name: String) {
            val (earlierLine, earlierCode) = seen[name] ?: return
            error(
                "$where : le nom [$name] est deja donne au code $earlierCode, ligne $earlierLine ; " +
                    "un nom ne designe qu'une fiche (code $code ici).",
            )
        }

        private fun rejectLabel(where: String, code: String, name: String) {
            val owners = codesByLabel[name] ?: return
            val others = owners - code
            check(others.isEmpty()) {
                "$where : le nom [$name] est le libelle du code ${others.sorted().joinToString()} ; " +
                    "les fiches seraient a egalite."
            }
            error("$where : le nom [$name] est deja le libelle du code $code, il ne sert a rien.")
        }
    }
}
