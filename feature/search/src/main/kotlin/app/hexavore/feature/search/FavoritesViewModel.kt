package app.hexavore.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.diary.FavoriteDish
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.food.SearchText
import app.hexavore.domain.usecase.ObserveFavoriteDishes
import app.hexavore.domain.usecase.RemoveFavoriteDish
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** L'état de la liste des favoris. */
internal sealed interface FavoritesUiState {
    data object Loading : FavoritesUiState

    data class Content(val query: String, val favorites: List<FavoriteDish>) : FavoritesUiState {
        /** Vrai quand la liste est vide **parce qu'on a filtré**, et non parce qu'il n'y a rien. */
        val filteredOut: Boolean get() = favorites.isEmpty() && query.isNotBlank()
    }

    /** La lecture a échoué. Rien d'autre à dire : le geste est le même, réessayer. */
    data object Error : FavoritesUiState
}

/**
 * Choisir un favori. Le filtre est fait ici, avec la normalisation de la recherche
 * (« creme » trouve « Crème »). Les composants portent le nom de leur fiche d'aujourd'hui.
 */
@HiltViewModel
internal class FavoritesViewModel @Inject constructor(
    observeFavoriteDishes: ObserveFavoriteDishes,
    private val removeFavoriteDish: RemoveFavoriteDish,
) : ViewModel() {
    private val query = MutableStateFlow("")

    val uiState: StateFlow<FavoritesUiState> =
        combine(observeFavoriteDishes(), query) { all, typed ->
            FavoritesUiState.Content(query = typed, favorites = all.matching(typed))
        }
            .map<FavoritesUiState.Content, FavoritesUiState> { it }
            .catch { emit(FavoritesUiState.Error) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS),
                initialValue = FavoritesUiState.Loading,
            )

    fun onQueryChange(value: String) {
        query.value = value
    }

    /** Retire un favori. La liste observe : il disparaît seul. */
    fun onDelete(id: FavoriteDishId) {
        viewModelScope.launch { runCatching { removeFavoriteDish(id) } }
    }

    private companion object {
        const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
    }
}

/** Les favoris dont le nom contient la saisie, sur le nom seul. */
private fun List<FavoriteDish>.matching(query: String): List<FavoriteDish> {
    val normalised = SearchText.normalise(query)
    return if (normalised.isBlank()) this else filter { SearchText.normalise(it.name).contains(normalised) }
}
