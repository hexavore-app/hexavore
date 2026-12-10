package app.hexavore.feature.entry

import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.PhotoFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Les trois gestes de l'en-tête, qui portent sur le plat entier : copier, supprimer,
 * signaler.
 */
internal class DraftHeaderActions(
    private val filing: DraftFiling,
    private val dishId: DishId?,
    private val scope: CoroutineScope,
    private val form: StateFlow<EntryForm?>,
    private val photo: StateFlow<PhotoFile?>,
    private val status: MutableStateFlow<EntryViewModel.Status>,
) {
    /**
     * Le jour de la dernière copie, jusqu'à ce que l'écran l'ait annoncé : une nouvelle,
     * pas un état.
     */
    private val copie = MutableStateFlow<LocalDate?>(null)

    val copied: StateFlow<LocalDate?> = copie.asStateFlow()

    /** Le message est passé. */
    fun copyShown() {
        copie.value = null
    }

    /**
     * Recopie le plat sur un autre jour sans quitter l'écran : l'original reste, et l'on
     * peut recopier sur plusieurs matins. Le jour atteint est annoncé, car la copie ne se
     * voit pas.
     */
    fun copyTo(date: LocalDate) {
        val source = dishId ?: return
        scope.launch {
            // Seul un succes s'annonce.
            runCatching { filing.copyTo(source, date) }
                .getOrNull()
                ?.let { copie.value = date }
        }
    }

    /** Supprime le plat, comme vider ses lignes une à une. */
    fun delete() {
        val source = dishId ?: return
        scope.launch {
            runCatching { filing.delete(source) }
            status.value = EntryViewModel.Status.SAVED
        }
    }

    /**
     * Signale la proposition affichée : l'échange entier et la photo partent dans un
     * courriel prérempli que l'utilisateur envoie lui-même. Les libellés viennent de
     * l'écran. Sans application de courriel, l'échec se dit.
     */
    fun report(subject: String, body: String) {
        val current = form.value ?: return
        scope.launch {
            val ouvert = runCatching {
                filing.reporting.report(current.toDraft(), photo.value, subject, body)
            }.getOrDefault(false)
            if (!ouvert) echec.value = true
        }
    }

    /**
     * Le signalement n'a trouvé personne, jusqu'à ce que l'écran l'ait dit. Même forme que
     * [copied].
     */
    private val echec = MutableStateFlow(false)

    val reportFailed: StateFlow<Boolean> = echec.asStateFlow()

    /** Le message est passé. */
    fun reportFailureShown() {
        echec.value = false
    }
}
