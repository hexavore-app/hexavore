package app.hexavore.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.food.FavoriteFoods
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodCategory
import app.hexavore.domain.food.FoodCitations
import app.hexavore.domain.food.FoodFilter
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodSearch
import app.hexavore.domain.food.FoodStore
import app.hexavore.domain.food.FoodTrait
import app.hexavore.domain.food.ProductResults
import app.hexavore.domain.food.ProductSearch
import app.hexavore.domain.food.RecentFoods
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * L'écran de recherche. L'anti-rebond (120 ms) et le seuil de deux caractères vivent ici,
 * pas dans le port, que le résolveur d'IA interroge sans clavier. Deux caractères :
 * « riz », « thé », « œuf ». [flatMapLatest] abandonne la recherche précédente.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
internal class SearchViewModel @Inject constructor(
    private val foodSearch: FoodSearch,
    private val favorites: FavoriteFoods,
    private val store: FoodStore,
    private val citations: FoodCitations,
    private val productSearch: ProductSearch,
    recentFoods: RecentFoods,
) : ViewModel() {
    private val typed = MutableStateFlow("")

    /** Ce que le champ porte, pour que la saisie manuelle parte du bon nom. */
    val query: StateFlow<String> = typed

    /**
     * La fiche choisie, versée au catalogue : son identifiant définitif voyage, pas le
     * provisoire.
     */
    private val chosen = MutableStateFlow<FoodId?>(null)
    val picked: StateFlow<FoodId?> = chosen

    /**
     * La recherche distante, hors de [uiState] (elle se pose sous les résultats). Remise à
     * zéro quand la requête change.
     */
    private val remoteSearch = MutableStateFlow<RemoteSearch>(RemoteSearch.Offered)
    val remote: StateFlow<RemoteSearch> = remoteSearch

    /** La fiche dont la corbeille vient d'être touchée, et ce qu'il faut en dire. */
    private val pendingDeletion = MutableStateFlow<FoodDeletion?>(null)
    val deletion: StateFlow<FoodDeletion?> = pendingDeletion

    /** Les pastilles retenues, hors de [uiState] : le bandeau reste dans les cinq états. */
    private val active = MutableStateFlow(FoodFilter.NONE)
    val filter: StateFlow<FoodFilter> = active

    /** L'anti-rebond ne porte que sur la frappe, pas sur une pastille. */
    private val results: Flow<SearchUiState?> =
        combine(
            typed.map { it.trim() }.distinctUntilChanged().debounce(DEBOUNCE_MILLIS),
            active,
        ) { query, filter -> query to filter }
            .flatMapLatest { (query, filter) ->
                if (query.length < MINIMUM_CHARACTERS && filter.isEmpty) {
                    // `null` : pas de recherche, les raccourcis reprennent la main.
                    flow<SearchUiState?> { emit(null) }
                } else {
                    // Une pastille seule, champ vide : le mode parcours.
                    foodSearch.resultsFor(query, filter)
                }
            }

    val uiState: StateFlow<SearchUiState> =
        combine(
            results,
            recentFoods.observeRecent(RECENT_COUNT).catch { emit(emptyList()) },
            favorites.observeFavorites().catch { emit(emptyList()) },
        ) { found, recent, pinned ->
            found ?: SearchUiState.Shortcuts(recent = recent, favorites = pinned)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS),
            initialValue = SearchUiState.Shortcuts(recent = emptyList(), favorites = emptyList()),
        )

    fun onQueryChange(value: String) {
        typed.value = value
        remoteSearch.value = RemoteSearch.Offered
    }

    /**
     * Cherche ce nom chez Open Food Facts, sur un tap seulement (réseau). La ligne est
     * offerte même hors ligne : un test de connectivité ment.
     */
    fun onSearchRemotely() {
        val query = typed.value.trim()
        if (query.length < MINIMUM_CHARACTERS || remoteSearch.value == RemoteSearch.Searching) return

        remoteSearch.value = RemoteSearch.Searching
        viewModelScope.launch {
            val found = runCatching { productSearch.byName(query, REMOTE_LIMIT) }.getOrNull()
            remoteSearch.value = when (found) {
                is ProductResults.Found -> RemoteSearch.Results(found.products)
                else -> RemoteSearch.Unreachable
            }
        }
    }

    fun onToggleCategory(category: FoodCategory) {
        active.value = active.value.toggle(category)
    }

    fun onToggleTrait(trait: FoodTrait) {
        active.value = active.value.toggle(trait)
    }

    /**
     * Épingler, après [FoodStore.place] : sur l'identifiant provisoire, `setFavorite` ne
     * touchait aucune ligne. L'état se lit sur la fiche rendue par le catalogue.
     */
    fun onToggleFavorite(food: Food) {
        viewModelScope.launch {
            runCatching {
                val stored = store.place(food)
                favorites.setFavorite(stored.id, !stored.favorite)
            }
        }
    }

    fun onPick(food: Food) {
        viewModelScope.launch {
            // En cas d'echec d'ecriture, la fiche presentee sert de repli.
            chosen.value = runCatching { store.place(food).id }.getOrDefault(food.id)
        }
    }

    /**
     * Demande la suppression d'une fiche personnelle, avec le nombre d'entrées qui la
     * citent.
     */
    fun onDeleteRequested(food: Food) {
        viewModelScope.launch {
            val used = runCatching { citations.count(food.id) }.getOrDefault(0)
            pendingDeletion.value = FoodDeletion(food, used)
        }
    }

    fun onDeleteCancelled() {
        pendingDeletion.value = null
    }

    fun onDeleteConfirmed() {
        val target = pendingDeletion.value ?: return
        pendingDeletion.value = null
        viewModelScope.launch { runCatching { store.delete(target.food.id) } }
    }

    fun onPickHandled() {
        chosen.value = null
    }

    private companion object {
        // --- Reglages ---------------------------------------------------------
        /** La requête part 120 ms après la dernière frappe. */
        const val DEBOUNCE_MILLIS = 120L

        /** Dès le deuxième caractère. */
        const val MINIMUM_CHARACTERS = 2

        /** Les vingt derniers aliments distincts. */
        const val RECENT_COUNT = 20

        /** Moins que la recherche locale : chaque ligne passe par le réseau. */
        const val REMOTE_LIMIT = 20

        const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
    }
}

/**
 * `Searching` émis dans le flux (`onStart`) : une frappe qui annule la recherche annule
 * aussi son chargement. Le flux suit les écritures du catalogue.
 */
private fun FoodSearch.resultsFor(query: String, filter: FoodFilter): Flow<SearchUiState> =
    search(query, filter, SearchLimits.RESULTS)
        .map { foods ->
            if (foods.isEmpty()) SearchUiState.Empty(query) else SearchUiState.Results(query, foods)
        }.onStart { emit(SearchUiState.Searching) }
        .catch { emit(SearchUiState.Error) }

/** Les bornes de lecture, hors du `ViewModel` parce que la fonction ci-dessus en lit une. */
private object SearchLimits {
    /** Assez pour défiler ; trier trente fiches reste négligeable. */
    const val RESULTS = 30
}

/** La ligne Open Food Facts : quatre états, « offerte » n'est pas « rien trouvé ». */
internal sealed interface RemoteSearch {
    /** La ligne est là, personne ne l'a touchée. */
    data object Offered : RemoteSearch

    data object Searching : RemoteSearch

    /** Ce que le service rend. Une liste vide veut dire qu'il ne connaît pas ce nom. */
    data class Results(val foods: List<Food>) : RemoteSearch

    data object Unreachable : RemoteSearch
}

/** Une suppression à confirmer. [usedEntries] change la phrase. */
internal data class FoodDeletion(val food: Food, val usedEntries: Int)
