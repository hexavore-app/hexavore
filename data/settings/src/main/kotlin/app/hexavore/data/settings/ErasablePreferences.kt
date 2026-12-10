package app.hexavore.data.settings

import android.content.SharedPreferences
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.backup.StoredPreferences
import app.hexavore.domain.concurrency.DispatcherProvider
import kotlinx.coroutines.withContext

/**
 * Tout ce qui est rangé hors de la base, effacé.
 *
 * D'abord les magasins qui portent un flux, à qui l'on demande d'oublier (vider leur
 * fichier sous eux laisserait leur flux mentir). Puis les fichiers entiers, ce qui emporte
 * aussi ce que personne n'a modélisé. Les instances viennent de l'injection, pas des noms
 * de fichiers : un renommage ne peut pas laisser un fichier derrière.
 */
internal class ErasablePreferences(
    private val stores: FlowBackedStores,
    private val files: List<SharedPreferences>,
    private val dispatchers: DispatcherProvider,
) : StoredPreferences {
    override suspend fun erase() {
        stores.forgetAll()

        withContext(dispatchers.io) {
            // `commit` et non `apply` : l'effacement est fait quand on rend la main.
            files.forEach { it.edit().clear().commit() }
        }
    }
}

/** Les magasins qui portent un flux, à prévenir un à un. */
internal data class FlowBackedStores(
    val credentials: StoredAiCredentials,
    val contribution: StoredContributionSettings,
    val adjustment: StoredAdjustmentSettings,
    val notices: StoredNoticeSettings,
    val deep: StoredDeepAnalysisSettings,
    val reminders: StoredReminderSettings,
    /** L'interrupteur des astuces, que l'ecran des notifications observe. */
    val openings: StoredOpeningLedger,
) {
    /** Chacun remet son flux d'accord avec un disque qu'on s'apprete a vider. */
    suspend fun forgetAll() {
        AiProvider.entries.forEach { credentials.forget(it) }
        contribution.forget()
        adjustment.forget()
        notices.forget()
        deep.forget()
        reminders.forget()
        openings.forget()
    }
}
