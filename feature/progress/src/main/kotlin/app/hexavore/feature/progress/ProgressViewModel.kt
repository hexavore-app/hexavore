package app.hexavore.feature.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.progress.Achievement
import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Progress
import app.hexavore.domain.usecase.ClaimBadge
import app.hexavore.domain.usecase.ObserveGrowthKind
import app.hexavore.domain.usecase.ObserveProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Une récompense récupérée, que la jauge joue de [from] à [to] ; [reached] se fête ensuite,
 * si elle a fait passer un niveau.
 */
data class ClaimGain(val badge: Badge, val from: Long, val to: Long, val reached: Achievement.LevelReached?)

/**
 * La progression pour l'écran qui la déplie. Il n'écrit qu'une chose : la récompense d'un
 * palier, quand on la récupère (l'accueil fait avancer le reste). `Progress.NONE` d'abord :
 * une installation neuve est à zéro.
 */
@HiltViewModel
class ProgressViewModel @Inject constructor(
    observeProgress: ObserveProgress,
    observeGrowthKind: ObserveGrowthKind,
    private val claimBadge: ClaimBadge,
) : ViewModel() {
    val uiState: StateFlow<Progress> = observeProgress()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS), Progress.NONE)

    /** Ce qui pousse en tête de l'écran. La plante d'abord, comme une installation neuve. */
    val growthKind: StateFlow<GrowthKind> = observeGrowthKind()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS), GrowthKind.PLANT)

    private val claiming = MutableStateFlow<ClaimGain?>(null)

    /** La récompense que la jauge joue ; une à la fois. */
    val gain: StateFlow<ClaimGain?> = claiming.asStateFlow()

    private var claim: Job? = null

    private val toCelebrate = MutableStateFlow<Achievement.LevelReached?>(null)

    /** Le niveau à fêter, une fois la jauge arrivée. */
    val celebrating: StateFlow<Achievement.LevelReached?> = toCelebrate.asStateFlow()

    /**
     * Verse la récompense de [badge]. Rien tant que la précédente se joue : un double
     * toucher ne paie pas deux fois.
     */
    fun onClaim(badge: Badge) {
        val progress = uiState.value
        if (claiming.value != null || badge !in progress.claimable) return
        val from = progress.points
        // Montre tout de suite : la jauge part pendant que le depot ecrit.
        claiming.value = ClaimGain(badge, from, from + badge.reward, reached = null)
        claim = viewModelScope.launch {
            val reached = claimBadge(progress, badge)
            claiming.value = claiming.value?.copy(reached = reached)
        }
    }

    /** La jauge est arrivée : le niveau passé se fête, une fois l'écriture finie. */
    fun onGainShown() {
        viewModelScope.launch {
            claim?.join()
            toCelebrate.value = claiming.value?.reached
            claiming.value = null
        }
    }

    fun onCelebrated() {
        toCelebrate.value = null
    }

    private companion object {
        /** Le delai standard du projet : une rotation ne relance pas la lecture. */
        const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
    }
}
