package app.hexavore.feature.capture

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.core.designsystem.component.SlowAnalysis
import app.hexavore.core.ui.FormMemory
import app.hexavore.domain.ai.AiError
import app.hexavore.domain.ai.AiSettings
import app.hexavore.domain.ai.PhotoConsent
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
import kotlinx.serialization.builtins.serializer
import javax.inject.Inject

/**
 * La photo réduite, comparée par identité : une `data class` autour d'un tableau
 * comparerait mal et recomposerait à chaque image.
 */
@Stable
internal class ReducedPhoto(val jpeg: ByteArray)

/**
 * Ce que l'écran d'IA montre : une photo, une phrase, ou les deux ([analysable]). Les deux
 * survivent à un échec.
 */
@Immutable
internal data class AnalyseUiState(
    val photo: ReducedPhoto? = null,
    /** Le texte : sans photo il décrit le repas, avec photo il le précise. */
    val text: String = "",
    val analysing: Boolean = false,
    /**
     * `true` pendant la seconde tentative après un fournisseur saturé, pour le dire.
     * Distinct de [analysing], vrai pendant toute l'opération.
     */
    val retrying: Boolean = false,
    /** `true` quand le modèle a répondu et qu'on estime ce que le catalogue ne connaît pas. */
    val estimating: Boolean = false,
    /**
     * Qui fait attendre, après dix secondes ; `null` sinon. Une note sous l'indicateur, pas
     * une étape.
     */
    val slow: SlowAnalysis? = null,
    /** L'issue du dernier essai, quand il a échoué. Effacée dès qu'on relance. */
    val error: AiError? = null,
    /**
     * `true` quand l'avertissement doit précéder l'envoi. [provider] n'est que le nom à y
     * écrire.
     */
    val consentNeeded: Boolean = false,
    /** Le fournisseur actif, nommé par l'avertissement. Vide si rien n'est configuré. */
    val provider: String = "",
    /**
     * `true` quand la proposition est déposée et que l'écran doit partir. Un drapeau,
     * consommé une fois par l'écran.
     */
    val analysed: Boolean = false,
) {
    /** Une photo **ou** une phrase : l'un des deux suffit, et rien ne suffit sans eux. */
    val analysable: Boolean get() = (photo != null || text.isNotBlank()) && !analysing
}

/**
 * L'écran d'IA : de la photo ou de la phrase au dépôt des propositions. Il reçoit un JPEG
 * déjà réduit, sans caméra ni `Uri`, ce qui le garde testable sur la JVM. Annuler coupe la
 * requête.
 */
@HiltViewModel
internal class AnalyseViewModel @Inject constructor(
    private val analyseMeal: AnalyseMeal,
    private val consent: PhotoConsent,
    private val settings: AiSettings,
    savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    /**
     * La phrase en cours, gardée à travers la mort du processus. Pas la photo : trop lourde
     * pour l'état sauvegardé.
     */
    private val memory = FormMemory(savedStateHandle, MEMORY_KEY, String.serializer())

    private val state = MutableStateFlow(AnalyseUiState(text = memory.recall().orEmpty()))
    val uiState: StateFlow<AnalyseUiState> = state.asStateFlow()

    /** L'analyse en vol, gardée pour pouvoir la couper. */
    private var analysis: Job? = null

    /**
     * Ce que l'analyse annonce, écrit dans l'état. Une estimation qui commence clôt la
     * relance.
     */
    private val progress = object : AnalysisProgress {
        override suspend fun retrying() = state.update { it.copy(retrying = true) }

        override suspend fun estimating() = state.update { it.copy(retrying = false, estimating = true) }

        // Le fournisseur relu est celui de l'appel en vol.
        override suspend fun slow() {
            val provider = runCatching { settings.current() }.getOrNull()?.provider
            state.update { it.copy(slow = SlowAnalysis.of(provider)) }
        }
    }

    fun onPhoto(jpeg: ByteArray) {
        // Une nouvelle photo efface l'echec precedent.
        state.update { it.copy(photo = ReducedPhoto(jpeg), error = null) }
    }

    /**
     * Retire la photo et garde le texte : on passe d'un mode à l'autre sans quitter
     * l'écran.
     */
    fun onRemovePhoto() {
        state.update { it.copy(photo = null, error = null) }
    }

    fun onText(text: String) {
        state.update { it.copy(text = text) }
        memory.keep(text)
    }

    /**
     * Lance l'analyse, ou demande d'abord l'accord, pour une photo seulement, au moment de
     * l'envoi.
     */
    fun onAnalyse() {
        val current = state.value
        if (!current.analysable) return

        analysis = viewModelScope.launch {
            if (current.photo != null && !consent.accepted()) {
                state.update { it.copy(consentNeeded = true, provider = providerName()) }
                return@launch
            }
            analyse(current)
        }
    }

    /** L'avertissement accepté : on enregistre, et on envoie dans la foulée. */
    fun onConsent() {
        val current = state.value
        if (current.photo == null) return

        state.update { it.copy(consentNeeded = false) }
        analysis = viewModelScope.launch {
            consent.accept()
            analyse(current)
        }
    }

    /** L'avertissement refusé : rien ne part, et la photo reste là. */
    fun onConsentDeclined() {
        state.update { it.copy(consentNeeded = false) }
    }

    /** Coupe l'appel en vol : l'annulation traverse l'adaptateur et ferme la connexion. */
    fun onCancel() {
        analysis?.cancel()
        analysis = null
        state.update { it.settled() }
    }

    /** Après le départ vers la validation, pour qu'un retour ne reparte pas aussitôt. */
    fun onNavigated() {
        state.update { it.copy(analysed = false) }
    }

    /** Ce qui part : la photo s'il y en a une, le texte devenant sa précision. */
    private suspend fun analyse(shown: AnalyseUiState) {
        state.update { it.settled().copy(analysing = true, error = null) }
        val written = shown.text.trim()

        // Rien n'entoure cet appel : l'annulation doit traverser, et `onCancel` a deja
        // remis l'ecran en etat.
        val outcome = when (val photo = shown.photo) {
            null -> analyseMeal(RecognitionInput.Text(written), progress)
            else -> analyseMeal(RecognitionInput.Photo(photo.jpeg, written.ifBlank { null }), progress)
        }

        state.update { current ->
            when (outcome) {
                is RecognitionOutcome.Recognized -> current.settled().copy(analysed = true)
                is RecognitionOutcome.Failed -> current.settled().copy(error = outcome.error)
            }
        }
    }

    /** Le fournisseur actif, pour que l'avertissement le nomme. */
    private suspend fun providerName(): String =
        runCatching { settings.current() }.getOrNull()?.provider?.displayName.orEmpty()

    private companion object {
        const val MEMORY_KEY = "hexavore.analyse.text"
    }
}

/** L'écran quand plus rien n'est en vol : tout ce qui dit l'attente retombe ensemble. */
private fun AnalyseUiState.settled(): AnalyseUiState =
    copy(analysing = false, retrying = false, estimating = false, slow = null)
