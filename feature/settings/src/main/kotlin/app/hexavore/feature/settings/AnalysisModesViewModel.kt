package app.hexavore.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.ai.AiCredentials
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Dit si l'analyse approfondie sera prise : elle se fait dès que le fournisseur actif sait
 * appeler des outils.
 */
@HiltViewModel
internal class AnalysisModesViewModel @Inject constructor(credentials: AiCredentials) : ViewModel() {
    val uiState: StateFlow<ModesUiState> = credentials
        .observe()
        .map { ModesUiState(toolingAvailable = it.active?.tooling == true) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ModesUiState())
}

/** [toolingAvailable] : le fournisseur actif sait appeler des outils. */
internal data class ModesUiState(val toolingAvailable: Boolean = false)
