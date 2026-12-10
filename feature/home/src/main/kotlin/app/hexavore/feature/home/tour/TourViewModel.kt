package app.hexavore.feature.home.tour

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.tour.TourSettings
import app.hexavore.domain.usecase.HideTourSample
import app.hexavore.domain.usecase.ShowTourSample
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Le déroulé du tour. Il reprend d'abord les plats d'exemple qu'un tour interrompu aurait
 * laissés. Le souvenir ne se pose qu'aux trois fins qui répondent (« Passer », « J'ai
 * compris », « Configurer ») : fermer l'application au milieu ne compte pas.
 */
@HiltViewModel
class TourViewModel @Inject constructor(
    private val settings: TourSettings,
    private val showSample: ShowTourSample,
    private val hideSample: HideTourSample,
    private val replay: TourReplay,
) : ViewModel() {
    private val current = MutableStateFlow<TourStep?>(null)

    /** L'étape affichée, ou `null` quand il n'y a pas de tour en cours. */
    val step: StateFlow<TourStep?> = current.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { hideSample() }

            val seen = runCatching { settings.observeSeen().first() }.getOrDefault(true)
            if (!seen || (replay.always && !reponduDansCeProcessus)) {
                runCatching { showSample() }
                current.value = TourStep.entries.first()
            }
        }
    }

    /** Passe à la suite, ou termine. */
    fun onNext(keyless: Boolean) {
        val suivante = current.value?.next(keyless)
        if (suivante == null) onFinish() else current.value = suivante
    }

    /** Le tour est fini : le souvenir se pose, les plats d'exemple repartent. */
    fun onFinish() {
        current.value = null
        reponduDansCeProcessus = true
        viewModelScope.launch {
            runCatching { settings.markSeen() }
            runCatching { hideSample() }
        }
    }

    /** Partir poser une clé répond au tour : il est fini. */
    fun onConfigure() = onFinish()

    private companion object {
        /**
         * Le tour a-t-il ete congedie depuis le demarrage ? Le rejeu d'essai porte sur le
         * lancement, pas sur chaque retour a l'accueil.
         */
        @Volatile
        private var reponduDansCeProcessus = false
    }
}
