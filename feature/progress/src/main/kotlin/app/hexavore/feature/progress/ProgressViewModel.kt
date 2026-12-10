package app.hexavore.feature.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Progress
import app.hexavore.domain.usecase.ObserveGrowthKind
import app.hexavore.domain.usecase.ObserveProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * La progression pour l'écran qui la déplie. Il n'écrit rien (l'accueil fait avancer).
 * `Progress.NONE` d'abord : une installation neuve est à zéro.
 */
@HiltViewModel
class ProgressViewModel @Inject constructor(observeProgress: ObserveProgress, observeGrowthKind: ObserveGrowthKind) :
    ViewModel() {
    val uiState: StateFlow<Progress> = observeProgress()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS), Progress.NONE)

    /** Ce qui pousse en tête de l'écran. La plante d'abord, comme une installation neuve. */
    val growthKind: StateFlow<GrowthKind> = observeGrowthKind()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS), GrowthKind.PLANT)

    private companion object {
        /** Le delai standard du projet : une rotation ne relance pas la lecture. */
        const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
    }
}
