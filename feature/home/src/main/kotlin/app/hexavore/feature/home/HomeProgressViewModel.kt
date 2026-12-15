package app.hexavore.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.progress.Achievement
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Progress
import app.hexavore.domain.progress.Vitality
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
import kotlinx.coroutines.flow.update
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
     * Ce qui attend d'être fêté : un rattrapage peut faire tomber plusieurs paliers, et le
     * niveau avec.
     */
    private val toCelebrate = MutableStateFlow<List<Achievement>>(emptyList())
    val celebrating: StateFlow<List<Achievement>> = toCelebrate.asStateFlow()

    /**
     * Ce qui a déjà été fêté dans cette session : le flux repart à chaque retour sur
     * l'accueil, et la gerbe se rejouait.
     */
    private val celebrated = mutableSetOf<Achievement>()

    /**
     * Les points gagnés depuis que l'accueil les a montrés, que l'anneau joue avec le halo.
     * Rien au premier relevé : une ouverture de l'application n'est pas un gain.
     */
    private val rising = MutableStateFlow<PointsGain?>(null)
    val gain: StateFlow<PointsGain?> = rising.asStateFlow()
    private var lastPoints: Long? = null
    private var lastStreak: Int? = null
    private var lastVitality: Vitality? = null

    val uiState: StateFlow<Progress> = observeProgress()
        .onEach { progress ->
            // Avant les celebrations : l'accueil les retient tant qu'un gain reste a jouer.
            noteGain(progress.points, progress.streaks.logging, progress.vitality)
            val fallen = listOfNotNull(advanceProgress(progress)).filterNot { it in celebrated }
            if (fallen.isEmpty()) return@onEach
            // Marque avant de montrer.
            celebrated += fallen
            toCelebrate.value = toCelebrate.value + fallen
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS), Progress.NONE)

    private fun noteGain(points: Long, streak: Int, vitality: Vitality) {
        val last = lastPoints
        val climbed = streak.takeIf { lastStreak?.let { it < streak } == true }
        val regrew = lastVitality == Vitality.WILTED && vitality != Vitality.WILTED
        if (last != null && points > last) {
            rising.update {
                PointsGain(
                    from = it?.from ?: last,
                    to = points,
                    streak = climbed ?: it?.streak,
                    regrew = regrew || it?.regrew == true,
                )
            }
        }
        lastPoints = maxOf(last ?: points, points)
        lastStreak = streak
        lastVitality = vitality
    }

    /** L'anneau a montré les points jusqu'à [upTo] ; ce qui est venu depuis reste à jouer. */
    fun onGainShown(upTo: Long) {
        rising.update { gain -> gain?.takeIf { it.to > upTo }?.copy(from = upTo, streak = null, regrew = false) }
    }

    /** Le premier de la file a été fêté ; chacun a son animation. */
    fun onCelebrated() {
        viewModelScope.launch { toCelebrate.value = toCelebrate.value.drop(1) }
    }

    private companion object {
        const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
    }
}
