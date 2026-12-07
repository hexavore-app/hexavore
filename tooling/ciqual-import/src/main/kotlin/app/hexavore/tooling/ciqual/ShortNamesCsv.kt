package app.hexavore.tooling.ciqual

import java.io.File

/** Un titre court associé à un code CIQUAL. */
internal data class CiqualShortName(val code: String, val shortName: String)

/**
 * Les titres courts, produits par un modèle et relus à la main. Le libellé d'origine ne
 * bouge pas : il relie à la source et sert à la recherche. Versionné et corrigeable ; un
 * code inconnu, un titre vide ou plus long que l'original arrête l'import.
 */
internal object ShortNamesCsv {
    private const val HEADER = "code_ciqual,titre_court"
    private const val COLUMNS = 2

    /** Au-delà, une ligne de liste se tronque. */
    const val MAX_LENGTH = 40

    /** En deçà, rien à raccourcir. */
    const val WORTH_SHORTENING = 30

    /** Un fichier absent ou vide rend une liste vide : l'état avant toute passe. */
    fun read(file: File, names: Map<String, String>): List<CiqualShortName> {
        val lines =
            file
                .takeIf(File::exists)
                ?.readLines()
                .orEmpty()
                .map(String::trim)
                .withIndex()
                .filter { (_, line) -> line.isNotEmpty() && !line.startsWith("#") }

        val header = lines.firstOrNull()
        return when (header) {
            null -> emptyList()
            else -> {
                check(header.value == HEADER) {
                    "${file.name}:${header.index + 1} : en-tete attendu [$HEADER], lu [${header.value}]."
                }
                lines
                    .drop(1)
                    .map { (index, line) -> parse(file, index + 1, line, names) }
                    .also { rejectDuplicates(file, it) }
            }
        }
    }

    private fun parse(file: File, lineNumber: Int, line: String, names: Map<String, String>): CiqualShortName {
        // Sur la premiere virgule : un titre peut en contenir une.
        val separator = line.indexOf(',')
        check(separator > 0) { "${file.name}:$lineNumber : $COLUMNS colonnes attendues, separateur introuvable." }

        val code = line.take(separator).trim()
        val title = line.drop(separator + 1).trim()
        val original = names[code]

        check(original != null) { "${file.name}:$lineNumber : le code CIQUAL $code n'existe pas dans la table." }
        check(title.isNotBlank()) { "${file.name}:$lineNumber : titre court vide." }
        check(title.length <= MAX_LENGTH) {
            "${file.name}:$lineNumber : titre de ${title.length} caracteres, $MAX_LENGTH au plus [$title]."
        }
        // Un titre plus long n'est pas un raccourci.
        check(title.length < original.length) {
            "${file.name}:$lineNumber : titre plus long que le libelle d'origine [$title] >= [$original]."
        }

        return CiqualShortName(code = code, shortName = title)
    }

    /** Un titre court par aliment au plus. */
    private fun rejectDuplicates(file: File, titles: List<CiqualShortName>) {
        val offenders =
            titles
                .groupBy { it.code }
                .filterValues { it.size > 1 }
                .map { (code, duplicates) -> "  $code : ${duplicates.joinToString { it.shortName }}" }

        check(offenders.isEmpty()) {
            "${file.name} : plusieurs titres courts pour un meme aliment.\n" + offenders.joinToString("\n")
        }
    }

    /** Réécrit le fichier trié par code : le diff reste lisible. */
    fun write(file: File, titles: List<CiqualShortName>) {
        val body = titles.sortedBy { it.code }.joinToString("\n") { "${it.code},${it.shortName}" }
        file.writeText(PREAMBLE + HEADER + "\n" + body + "\n")
    }

    private val PREAMBLE =
        """
        |# Titres courts, associes a un code CIQUAL.
        |#
        |# Les libelles de l'ANSES decrivent une preparation complete -- « Poulet,
        |# blanc, sans peau, cuit au four, sans matiere grasse ajoutee » -- et trois
        |# d'entre eux rendent une liste illisible. Cette table porte le raccourci.
        |#
        |# Le libelle d'origine ne bouge jamais : c'est lui qui relie la fiche a sa
        |# source, et c'est sur lui que la recherche compare. Un titre court n'est
        |# qu'un affichage.
        |#
        |# Produit par la tache `generateShortNames`, puis **relu et corrigeable a la
        |# main**. Une correction survit a la generation suivante, qui ne redemande
        |# que les codes absents de ce fichier.
        |#
        |# Un titre doit etre plus court que son libelle d'origine et tenir en
        |# $MAX_LENGTH caracteres, sans quoi l'import s'arrete en nommant la ligne.
        |
        |
        """.trimMargin()
}
