package app.hexavore.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.diary.FavoriteDish
import app.hexavore.domain.usecase.ObserveFavoriteDishes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * La liste des favoris, en lecture seule, les plus rejoués d'abord, les composants au nom
 * de leur fiche d'aujourd'hui. On les corrige sur l'écran de saisie.
 */
@HiltViewModel
internal class FavoritesSettingsViewModel @Inject constructor(observeFavoriteDishes: ObserveFavoriteDishes) :
    ViewModel() {
    val uiState: StateFlow<FavoritesUiState> =
        observeFavoriteDishes()
            .map<List<FavoriteDish>, FavoritesUiState> { FavoritesUiState.Loaded(it) }
            // Une lecture ratee donne une liste vide.
            .catch { emit(FavoritesUiState.Loaded(emptyList())) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS),
                initialValue = FavoritesUiState.Loading,
            )

    private companion object {
        const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
    }
}

/** Ce que l'écran des favoris montre. */
internal sealed interface FavoritesUiState {
    data object Loading : FavoritesUiState

    /** La liste, éventuellement vide. */
    data class Loaded(val favorites: List<FavoriteDish>) : FavoritesUiState
}
