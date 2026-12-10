package app.hexavore.domain.usecase

import app.hexavore.domain.ai.AiError
import app.hexavore.domain.ai.BUSY_RETRY_DELAY_MILLIS
import app.hexavore.domain.ai.FoodRecognizer
import app.hexavore.domain.ai.PendingProposal
import app.hexavore.domain.ai.RecognitionInput
import app.hexavore.domain.ai.RecognitionOutcome
import app.hexavore.domain.ai.SLOW_ANALYSIS_MILLIS
import app.hexavore.domain.diary.EntrySource
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Soumet un repas au modèle, résout sa proposition et dépose le brouillon. Un seul chemin
 * d'analyse pour l'écran d'IA et la barre du bas.
 *
 * Dans l'ordre : reconnaissance, résolution (qui peut rappeler le fournisseur pour estimer,
 * sous le même indicateur d'attente), photo, dépôt. La photo est rangée avant le dépôt, que
 * l'écran de validation lit avec elle. La source se déduit de l'entrée. Rien n'est déposé
 * en cas d'échec : l'appelant garde la phrase et la photo.
 */
class AnalyseMeal(
    private val recognizer: FoodRecognizer,
    private val pending: PendingProposal,
    private val stagePhoto: StageDishPhoto,
    private val resolve: ResolveRecognition,
) {
    /**
     * @param progress ce que l'écran qui attend peut dire : une relance, une estimation,
     *   une attente au-delà de [SLOW_ANALYSIS_MILLIS]. Muet par défaut.
     * @return l'issue du port ; en cas de succès, le brouillon est déjà déposé.
     */
    suspend operator fun invoke(
        input: RecognitionInput,
        progress: AnalysisProgress = AnalysisProgress.Silent,
    ): RecognitionOutcome = coroutineScope {
        // Surveille l'attente a cote de l'analyse, et s'arrete avec elle.
        val watch = launch {
            delay(SLOW_ANALYSIS_MILLIS)
            progress.slow()
        }
        try {
            analyse(input, progress)
        } finally {
            watch.cancel()
        }
    }

    /** Les quatre gestes, dans leur ordre. */
    private suspend fun analyse(input: RecognitionInput, progress: AnalysisProgress): RecognitionOutcome {
        val outcome = recognizer.recognizeRetryingWhenBusy(input, progress)
        if (outcome !is RecognitionOutcome.Recognized) return outcome

        val draft = resolve(outcome.recognition, input.source(), onEstimating = progress::estimating)

        // Une description seule ecarte la photo qui trainait : le depot n'a qu'un
        // emplacement. Un echec ici n'annule pas une analyse payee.
        runCatching { stagePhoto((input as? RecognitionInput.Photo)?.jpeg) }
        pending.offer(draft.copy(request = input.request))

        return outcome
    }
}

/**
 * Ce que l'analyse annonce à l'écran qui l'attend : trois étapes nommées, muettes par
 * défaut. L'écran garde son indicateur et change sa phrase.
 */
interface AnalysisProgress {
    /** Le fournisseur s'est annoncé débordé, et une seconde tentative part. */
    suspend fun retrying() = Unit

    /**
     * Le modèle a répondu et l'estimation part, pour ce que le catalogue ne connaît pas.
     * Rarement appelé.
     */
    suspend fun estimating() = Unit

    /** L'analyse dure depuis [SLOW_ANALYSIS_MILLIS] et continue. Une fois par analyse. */
    suspend fun slow() = Unit

    /** Rien à dire. */
    object Silent : AnalysisProgress
}

/**
 * Un `503` est réessayé une fois avant d'être montré : les modèles gratuits saturent aux
 * heures de repas, pour quelques secondes. La relance s'annonce
 * ([AnalysisProgress.retrying]) et ne coûte rien, un `503` n'étant pas facturé (au
 * contraire de [AiError.QuotaExceeded]).
 */
internal suspend fun FoodRecognizer.recognizeRetryingWhenBusy(
    input: RecognitionInput,
    progress: AnalysisProgress,
): RecognitionOutcome {
    val first = recognize(input)
    if (!first.busy()) return first

    progress.retrying()
    delay(BUSY_RETRY_DELAY_MILLIS)
    return recognize(input)
}

private fun RecognitionOutcome.busy(): Boolean = this is RecognitionOutcome.Failed && error == AiError.ProviderBusy

/** D'où vient le plat, du seul fait de ce qu'on a envoyé. */
private fun RecognitionInput.source(): EntrySource = when (this) {
    is RecognitionInput.Photo -> EntrySource.PHOTO_AI
    is RecognitionInput.Text -> EntrySource.TEXT_AI
}
