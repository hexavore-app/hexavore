package app.hexavore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.goal.Goals
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Par où l'application ouvre. `null` tant qu'on ne sait pas : rien ne s'affiche. */
enum class StartDestination {
    ONBOARDING,
    HOME,
}

/**
 * Décide de la première destination : l'accueil si un objectif existe. Une lecture ratée
 * ouvre l'accueil (l'onboarding écraserait un profil).
 */
@HiltViewModel
class StartDestinationViewModel @Inject constructor(goals: Goals) : ViewModel() {
    /**
     * Lu une fois, pas observé : un changement de départ ferait reconstruire le `NavHost`
     * et vider la pile.
     */
    val destination: StateFlow<StartDestination?> =
        flow { emit(goals.observeCurrent().first()) }
            .map { if (it == null) StartDestination.ONBOARDING else StartDestination.HOME }
            .catch { emit(StartDestination.HOME) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS),
                initialValue = null,
            )

    private companion object {
        const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
    }
}
