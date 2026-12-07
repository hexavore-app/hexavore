package app.hexavore.domain.usecase

import app.hexavore.domain.ai.AiError
import app.hexavore.domain.ai.Correction
import app.hexavore.domain.ai.FoodRecognizer
import app.hexavore.domain.ai.ProposedLine
import app.hexavore.domain.ai.RecognitionInput
import app.hexavore.domain.ai.RecognitionOutcome
import app.hexavore.domain.ai.SLOW_ANALYSIS_MILLIS
import app.hexavore.domain.diary.DraftLine
import app.hexavore.domain.diary.EntryDraft
import app.hexavore.domain.diary.EntrySource
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Renvoie au modèle une proposition qu'il a ratée, avec la précision de l'utilisateur, et
 * rend les lignes corrigées, déjà résolues.
 *
 * Le modèle reçoit le même repas (la photo à l'écran, ou la phrase) et **seulement les
 * lignes qu'il avait proposées** : une ligne ajoutée à la main n'est pas à lui, et la lui
 * montrer la ferait revenir en double. Rien n'est déposé : l'écran remplace ses lignes
 * lui-même, et garde de quoi annuler.
 */
class ReviseMeal(private val recognizer: FoodRecognizer, private val resolve: ResolveRecognition) {
    /**
     * @param photo la photo du plat à l'écran, `null` s'il n'y en a plus. Une proposition
     *   faite sur photo qui l'a perdue repart de ses lignes et de la précision.
     * @param request ce que l'utilisateur dit qui ne va pas.
     */
    suspend operator fun invoke(
        draft: EntryDraft,
        photo: ByteArray?,
        request: String,
        progress: AnalysisProgress = AnalysisProgress.Silent,
    ): RevisionOutcome = coroutineScope {
        val watch = launch {
            delay(SLOW_ANALYSIS_MILLIS)
            progress.slow()
        }
        try {
            revise(draft, photo, request, progress)
        } finally {
            watch.cancel()
        }
    }

    private suspend fun revise(
        draft: EntryDraft,
        photo: ByteArray?,
        request: String,
        progress: AnalysisProgress,
    ): RevisionOutcome {
        val correction = Correction(lines = draft.lines.filter { it.proposed }.map { it.asProposed() }, request.trim())
        val input = if (draft.source == EntrySource.PHOTO_AI && photo != null) {
            RecognitionInput.Photo(photo, draft.request, correction)
        } else {
            RecognitionInput.Text(draft.request.orEmpty(), correction)
        }

        return when (val outcome = recognizer.recognizeRetryingWhenBusy(input, progress)) {
            is RecognitionOutcome.Failed -> RevisionOutcome.Failed(outcome.error)
            is RecognitionOutcome.Recognized -> {
                val revised = resolve(outcome.recognition, draft.source, onEstimating = progress::estimating)
                RevisionOutcome.Revised(revised.lines)
            }
        }
    }
}

/** Ce qu'une reprise peut répondre. Pas un `Result` : ces échecs sont attendus. */
sealed interface RevisionOutcome {
    /** Les lignes qui remplacent celles que le modèle avait proposées. Jamais vide. */
    data class Revised(val lines: List<DraftLine>) : RevisionOutcome

    data class Failed(val error: AiError) : RevisionOutcome
}

/** La ligne vient-elle du modèle ? Celles qu'on ajoute à la main n'ont pas de suggestion. */
val DraftLine.proposed: Boolean get() = suggestion != null

private fun DraftLine.asProposed() = ProposedLine(name = name, quantity = quantity, unit = unit.code)
