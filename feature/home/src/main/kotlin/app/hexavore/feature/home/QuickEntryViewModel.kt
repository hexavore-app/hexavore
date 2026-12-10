package app.hexavore.feature.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.core.designsystem.component.SlowAnalysis
import app.hexavore.domain.ai.AiError
import app.hexavore.domain.ai.AiSettings
import app.hexavore.domain.ai.RecognitionInput
import app.hexavore.domain.ai.RecognitionOutcome
import app.hexavore.domain.usecase.AnalyseMeal
import app.hexavore.domain.usecase.AnalysisProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Ce que la barre du bas montre pendant qu'une phrase part. Le texte tapé reste dans le
 * champ : un aller-retour par le modèle réécrirait la frappe.
 */
@Immutable
data class QuickEntryUiState(
    val analysing: Boolean = false,
    /**
     * `true` pendant la seconde tentative (fournisseur débordé), dit comme sur l'écran
     * d'IA.
     */
    val retrying: Boolean = false,
    /** `true` pendant l'estimation de ce que le catalogue ne connaît pas. */
    val estimating: Boolean = false,
    /** Qui fait attendre, après dix secondes ; `null` sinon. */
    val slow: SlowAnalysis? = null,
    /** L'issue du dernier envoi, quand il a échoué. Effacée dès qu'on relance. */
    val error: AiError? = null,
    /** `true` quand la proposition est déposée : l'accueil ouvre la validation, une fois. */
    val proposed: Boolean = false,
)

/**
 * La phrase de la barre du bas, envoyée sans ouvrir d'écran. Aucun accord demandé (il ne
 * concerne que la photo). Annuler coupe la requête.
 */
@HiltViewModel
internal class QuickEntryViewModel @Inject constructor(
    private val analyseMeal: AnalyseMeal,
    /** Le fournisseur, relu pour que la note des dix secondes le nomme. */
    private val settings: AiSettings,
) : ViewModel() {
    private val state = MutableStateFlow(QuickEntryUiState())
    val uiState: StateFlow<QuickEntryUiState> = state.asStateFlow()

    /** L'analyse en vol, gardée pour pouvoir la couper. */
    private var analysis: Job? = null

    /** Ce que l'analyse dit d'elle-même, sur la ligne d'attente de la barre. */
    private val progress = object : AnalysisProgress {
        override suspend fun retrying() = state.update { it.copy(retrying = true) }

        override suspend fun estimating() = state.update { it.copy(retrying = false, estimating = true) }

        override suspend fun slow() {
            val provider = runCatching { settings.current() }.getOrNull()?.provider
            state.update { it.copy(slow = SlowAnalysis.of(provider)) }
        }
    }

    /**
     * Envoie la phrase, sauf si elle est vide : la touche du clavier ne consulte pas le
     * bouton.
     */
    fun onSend(text: String) {
        val written = text.trim()
        if (written.isEmpty() || state.value.analysing) return

        state.update { it.settled().copy(analysing = true, error = null) }
        analysis = viewModelScope.launch {
            // Rien n'entoure cet appel : l'annulation doit traverser.
            val outcome = analyseMeal(RecognitionInput.Text(written), progress)
            state.update {
                when (outcome) {
                    is RecognitionOutcome.Recognized -> it.settled().copy(proposed = true)
                    is RecognitionOutcome.Failed -> it.settled().copy(error = outcome.error)
                }
            }
        }
    }

    fun onCancel() {
        analysis?.cancel()
        analysis = null
        state.update { it.settled() }
    }

    /** Après le départ vers la validation, pour qu'un retour ne reparte pas. */
    fun onNavigated() {
        state.update { it.copy(proposed = false) }
    }

    /** L'échec a été lu. La phrase, elle, est restée dans le champ. */
    fun onDismissError() {
        state.update { it.copy(error = null) }
    }
}

/** La barre quand plus rien n'est en vol : tout ce que l'attente affiche retombe ensemble. */
private fun QuickEntryUiState.settled(): QuickEntryUiState =
    copy(analysing = false, retrying = false, estimating = false, slow = null)
