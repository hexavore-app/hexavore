package app.hexavore.feature.settings

import java.time.LocalDateTime

/**
 * Ce que l'écran de sauvegarde montre. Un seul travail à la fois ([busy]). [message] dit ce
 * qui s'est passé ; l'écran choisit les mots.
 */
internal data class BackupUiState(
    val busy: Boolean = false,
    val message: BackupMessage? = null,
    /**
     * Quand la copie de sécurité a été prise, ou `null` : elle fait paraître le retour en
     * arrière.
     */
    val undoSince: LocalDateTime? = null,
)

/** Ce qu'un geste de sauvegarde a produit, avant d'être mis en mots. */
internal sealed interface BackupMessage {
    /** Le fichier est écrit. La taille est ce qui rassure — un export vide ne l'est pas. */
    data class Exported(val sizeBytes: Long) : BackupMessage

    /** Le document n'a pas pu être écrit : plein, retiré, ou refusé par son fournisseur. */
    data object ExportFailed : BackupMessage

    data class Restored(val entryCount: Int) : BackupMessage

    /** Le journal d'avant la dernière restauration est revenu. */
    data class Undone(val entryCount: Int) : BackupMessage

    /**
     * Le fichier vient d'une version plus récente, et rien n'a été touché : le message le
     * dit.
     */
    data class TooRecent(val formatVersion: Int) : BackupMessage

    /** Ni du gzip, ni du JSON, ni la bonne forme. Rien n'a été touché. */
    data object Unreadable : BackupMessage

    /** La restauration a échoué en cours d'écriture. La copie de sécurité, elle, est là. */
    data object RestoreFailed : BackupMessage

    data object Erased : BackupMessage
}
