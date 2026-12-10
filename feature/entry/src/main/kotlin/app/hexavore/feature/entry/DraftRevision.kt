package app.hexavore.feature.entry

import app.hexavore.core.designsystem.component.SlowAnalysis
import app.hexavore.domain.ai.AiError
import app.hexavore.domain.ai.AiSettings
import app.hexavore.domain.diary.DraftLine
import app.hexavore.domain.diary.PhotoBytes
import app.hexavore.domain.diary.PhotoFile
import app.hexavore.domain.usecase.AnalysisProgress
import app.hexavore.domain.usecase.ReviseMeal
import app.hexavore.domain.usecase.RevisionOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** De quoi reprendre une proposition : le modèle, la photo à l'écran, le fournisseur. */
class DraftRevising @Inject constructor(val revise: ReviseMeal, val photos: PhotoBytes, val settings: AiSettings)

/**
 * La reprise d'une proposition par le modèle, à la demande de l'utilisateur.
 *
 * Seules les lignes du modèle sont remplacées ; celles ajoutées à la main restent. Le
 * formulaire d'avant est gardé ([before]) : « Annuler la reprise » le rend tel quel, y
 * compris si la reprise a été pire que l'original.
 */
internal class DraftRevision(
    private val revising: DraftRevising,
    private val scope: CoroutineScope,
    private val form: MutableStateFlow<EntryForm?>,
    private val photo: StateFlow<PhotoFile?>,
) {
    private val phase = MutableStateFlow<RevisionPhase>(RevisionPhase.Idle)
    val state: StateFlow<RevisionPhase> = phase.asStateFlow()

    /** Le formulaire d'avant la dernière reprise, tant qu'on peut y revenir. */
    val before = MutableStateFlow<EntryForm?>(null)

    private var job: Job? = null

    private val progress = object : AnalysisProgress {
        override suspend fun slow() {
            val provider = runCatching { revising.settings.current() }.getOrNull()?.provider
            phase.update { if (it is RevisionPhase.Working) it.copy(slow = SlowAnalysis.of(provider)) else it }
        }
    }

    /** Ouvre la question « qu'est-ce qui ne va pas ? ». */
    fun ask() {
        if (phase.value == RevisionPhase.Idle) phase.value = RevisionPhase.Asking
    }

    /** Ferme la question, ou coupe la reprise en vol : le formulaire n'a pas bougé. */
    fun dismiss() {
        job?.cancel()
        phase.value = RevisionPhase.Idle
    }

    fun revise(request: String) {
        val current = form.value ?: return
        if (request.isBlank() || job?.isActive == true) return

        phase.value = RevisionPhase.Working()
        job = scope.launch {
            val bytes = photo.value?.let { runCatching { revising.photos.of(it) }.getOrNull() }
            // Le port ne lance rien ; ce filet couvre la resolution, qui lit la base.
            val outcome = runCatching { revising.revise(current.toDraft(), bytes, request, progress) }
                .getOrElse { failure ->
                    if (failure is CancellationException) throw failure
                    RevisionOutcome.Failed(AiError.Unparseable)
                }
            when (outcome) {
                is RevisionOutcome.Revised -> {
                    // Le formulaire du moment : une ligne ajoutee pendant l'attente reste.
                    val latest = form.value ?: current
                    before.value = latest
                    form.value = latest.revisedWith(outcome.lines)
                    phase.value = RevisionPhase.Idle
                }
                is RevisionOutcome.Failed -> phase.value = RevisionPhase.Failed(outcome.error)
            }
        }
    }

    /** Rend le formulaire d'avant la reprise. */
    fun undo() {
        val previous = before.value ?: return
        form.value = previous
        before.value = null
    }

    /** Après la mort du processus, de quoi annuler encore. */
    fun restore(previous: EntryForm?) {
        before.value = previous
    }
}

/** Où en est la reprise. La question reste affichée tant qu'elle n'a pas abouti. */
internal sealed interface RevisionPhase {
    data object Idle : RevisionPhase

    data object Asking : RevisionPhase

    data class Working(val slow: SlowAnalysis? = null) : RevisionPhase

    data class Failed(val error: AiError) : RevisionPhase
}

/**
 * Les lignes du modèle remplacées par les nouvelles, à leur place en tête ; celles ajoutées
 * à la main suivent. Le favori tombe, comme pour tout geste sur les lignes.
 */
internal fun EntryForm.revisedWith(lines: List<DraftLine>): EntryForm = copy(
    lines = lines.map(EntryFormLine::of) + this.lines.filter { it.suggestion == null },
    favoriteId = null,
)
