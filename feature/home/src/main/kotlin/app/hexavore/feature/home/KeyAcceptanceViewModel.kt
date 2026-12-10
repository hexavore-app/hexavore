package app.hexavore.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.ai.AcceptedKey
import app.hexavore.domain.ai.KeyAcceptance
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Ce que l'accueil dit au retour de l'écran des clés, où l'on va surtout depuis l'accueil.
 * Le hub a le même : deux `:feature` ne se voient pas.
 */
@HiltViewModel
internal class KeyAcceptanceViewModel @Inject constructor(private val acceptance: KeyAcceptance) : ViewModel() {
    val accepted: StateFlow<AcceptedKey?> = acceptance
        .observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS), null)

    /** La barre est passée, ou l'écran est parti : la nouvelle ne doit pas reparaître. */
    fun onShown() = acceptance.consume()

    private companion object {
        const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
    }
}
