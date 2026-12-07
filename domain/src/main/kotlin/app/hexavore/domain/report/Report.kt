package app.hexavore.domain.report

/**
 * Un rapport que l'utilisateur **choisit** d'envoyer : l'application prépare un courriel,
 * l'ouvre dans sa messagerie et s'arrête là. Pas de collecte, pas de serveur.
 */
data class Report(
    val subject: String,
    /** Le corps du courriel, lisible et relu avant l'envoi. */
    val body: String,
    /** Ce qui voyage à côté du texte — une photo, un échange trop long pour le corps. */
    val attachments: List<Attachment> = emptyList(),
)

/** Une pièce jointe, en mémoire. L'adaptateur décide où l'écrire. */
data class Attachment(val name: String, val mimeType: String, val bytes: ByteArray) {
    /** Comparée par son contenu : une `data class` comparerait le `ByteArray` par référence. */
    override fun equals(other: Any?): Boolean = this === other ||
        (other is Attachment && name == other.name && mimeType == other.mimeType && bytes.contentEquals(other.bytes))

    override fun hashCode(): Int = (name.hashCode() * HASH_STEP + mimeType.hashCode()) * HASH_STEP +
        bytes.contentHashCode()

    private companion object {
        const val HASH_STEP = 31
    }
}

/** Ouvre un courriel prérempli, et rien de plus. */
fun interface ReportSender {
    /** @return `false` si aucune application de messagerie n'a répondu. */
    suspend fun propose(report: Report): Boolean
}

/** L'adresse à laquelle ces rapports arrivent. Écrite une fois, ici. */
const val REPORT_ADDRESS = "contact@hexavore.app"
