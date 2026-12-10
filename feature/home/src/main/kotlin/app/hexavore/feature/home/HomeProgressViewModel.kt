package app.hexavore.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Progress
import app.hexavore.domain.usecase.AdvanceProgress
import app.hexavore.domain.usecase.ObserveGrowthKind
import app.hexavore.domain.usecase.ObserveProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * La progression vue de l'accueil, et c'est ici qu'elle avance (l'écran qu'on ouvre).
 * Avancer écrit dans le dépôt, qui réémet et relance le calcul ; le second tour n'écrit
 * rien, la boucle s'arrête.
 */
@HiltViewModel
class HomeProgressViewModel @Inject constructor(
    observeProgress: ObserveProgress,
    private val advanceProgress: AdvanceProgress,
    observeGrowthKind: ObserveGrowthKind,
) : ViewModel() {
    /** Ce qui pousse au centre de l'anneau. La plante d'abord, comme une installation neuve. */
    val growthKind: StateFlow<GrowthKind> = observeGrowthKind()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS), GrowthKind.PLANT)

    /**
     * Les paliers qui attendent d'être fêtés : un rattrapage peut en faire tomber
     * plusieurs.
     */
    private val toCelebrate = MutableStateFlow<List<Badge>>(emptyList())
    val celebrating: StateFlow<List<Badge>> = toCelebrate.asStateFlow()

    /**
     * Les paliers déjà fêtés dans cette session : le flux repart à chaque retour sur
     * l'accueil, et la gerbe se rejouait.
     */
    private val celebrated = mutableSetOf<Badge>()

    val uiState: StateFlow<Progress> = observeProgress()
        .onEach { progress ->
            val fallen = advanceProgress(progress).filterNot { it in celebrated }
            if (fallen.isEmpty()) return@onEach
            // Marque avant de montrer.
            celebrated += fallen
            toCelebrate.value = toCelebrate.value + fallen
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS), Progress.NONE)

    /** Le premier de la file a été fêté ; chacun a son animation. */
    fun onCelebrated() {
        viewModelScope.launch { toCelebrate.value = toCelebrate.value.drop(1) }
    }

    private companion object {
        const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
    }
}
