package app.hexavore.tooling.ciqual

/** Ce qu'on demande à raccourcir : un code, et le libellé publié par l'ANSES. */
internal data class LongLabel(val code: String, val name: String)

/**
 * Qui raccourcit un libellé. Une interface, pour tester sans réseau. Les titres se
 * rattachent par code ; un code non demandé est ignoré.
 */
internal fun interface ShortNamer {
    /** @return les titres rendus, par code. Les codes absents seront redemandés. */
    fun shorten(labels: List<LongLabel>): Map<String, String>
}

/**
 * La génération, sans réseau. Reprenable : ce qui est écrit n'est pas redemandé. Un titre
 * hors contrat est écarté et redemandé, jamais réparé.
 */
internal class ShortNames(private val namer: ShortNamer, private val batchSize: Int = BATCH_SIZE) {
    /**
     * @param labels tous les libellés de la table.
     * @param known ce que le fichier porte déjà.
     * @param onBatch reçoit tout ce qui est acquis après chaque lot, pour réécrire le
     *   fichier entier.
     */
    fun generate(
        labels: List<LongLabel>,
        known: List<CiqualShortName>,
        onBatch: (List<CiqualShortName>) -> Unit = {},
    ): List<CiqualShortName> {
        val settled = known.associateBy { it.code }.toMutableMap()

        pending(labels, known).chunked(batchSize).forEach { batch ->
            namer
                .shorten(batch)
                .mapNotNull { (code, title) -> accept(batch, code, title) }
                .forEach { settled[it.code] = it }
            onBatch(settled.values.toList())
        }
        return settled.values.toList()
    }

    /** Combien de libellés restent à demander, avant de dépenser quoi que ce soit. */
    fun pending(labels: List<LongLabel>, known: List<CiqualShortName>): List<LongLabel> {
        val settled = known.mapTo(mutableSetOf()) { it.code }
        return labels.filter { it.code !in settled && worthShortening(it) }
    }

    /** Le titre s'il tient le contrat, `null` sinon. Rattaché par code, pas par libellé. */
    private fun accept(batch: List<LongLabel>, code: String, title: String): CiqualShortName? {
        val asked = batch.firstOrNull { it.code == code } ?: return null
        val trimmed = title.trim()
        val valid = trimmed.isNotBlank() &&
            trimmed.length <= ShortNamesCsv.MAX_LENGTH &&
            trimmed.length < asked.name.length
        return CiqualShortName(code, trimmed).takeIf { valid }
    }

    private fun worthShortening(label: LongLabel) = label.name.length > ShortNamesCsv.WORTH_SHORTENING

    internal companion object {
        /**
         * Cinquante libellés par requête : la consigne ne se paie pas 3 484 fois, et la
         * réponse reste courte.
         */
        const val BATCH_SIZE = 50
    }
}
