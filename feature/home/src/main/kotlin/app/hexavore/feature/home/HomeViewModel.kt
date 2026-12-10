package app.hexavore.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.ai.AiCredentials
import app.hexavore.domain.ai.activeConfiguration
import app.hexavore.domain.appearance.DishDisplayStyle
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.SelectedDay
import app.hexavore.domain.goal.AdjustmentSuggestion
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.usecase.AdjustmentResponse
import app.hexavore.domain.usecase.FavoriteOutcome
import app.hexavore.domain.usecase.GetDaySummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * L'accueil : une journée, ses totaux, ses plats. Aucun calcul : le domaine rend un
 * [app.hexavore.domain.diary.DaySummary] complet, agrégé hors du fil principal.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    getDaySummary: GetDaySummary,
    dispatchers: DispatcherProvider,
    credentials: AiCredentials,
    private val presentation: DishPresentation,
    private val adjustment: DayAdjustment,
    private val gestures: DishGestures,
    private val selected: SelectedDay,
) : ViewModel() {
    /**
     * Le déclencheur de relecture : un flux terminé par une exception demande un nouvel
     * abonnement, que `flatMapLatest` fournit à chaque valeur.
     */
    private val attempts = MutableStateFlow(0)

    /**
     * La journee regardee, venue d'un port, ou `null` pour aujourd'hui : evaluee a chaque
     * lecture, un ecran ouvert la nuit passe au lendemain.
     */
    private val day: StateFlow<LocalDate?> = selected
        .observe()
        .stateIn(viewModelScope, SharingStarted.Eagerly, selected.current())

    /** Y a-t-il une clé. Hors de [uiState] : le journal et la clé échouent indépendamment. */
    val aiConfigured: StateFlow<Boolean?> = credentials
        .observe()
        .map { it.activeConfiguration() != null }
        .catch { emit(false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS),
            // `null` : on ne sait pas encore. Partir de `false` montrait la barre en alerte
            // chez qui a une cle.
            initialValue = null,
        )

    /** Le style des plats, `Eagerly` : la liste ne doit pas changer de style sous les yeux. */
    val dishStyle: StateFlow<DishDisplayStyle> = presentation.style()
        .stateIn(viewModelScope, SharingStarted.Eagerly, DishDisplayStyle.SIMPLE)

    /**
     * La correction proposée par l'adaptation, ou `null` (le cas normal). Hors de
     * [uiState], comme [aiConfigured]. L'écran ne la montre qu'aujourd'hui.
     */
    val suggestion: StateFlow<AdjustmentSuggestion?> = adjustment.suggestion()
        // Un echec ne fabrique pas de conseil.
        .catch { emit(null) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS),
            initialValue = null,
        )

    /**
     * Le système dans lequel la carte dit ses rythmes : celui des pesées.
     */
    val units: StateFlow<UnitSystem> = adjustment.units()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS),
            initialValue = UnitSystem.METRIC,
        )

    val uiState: StateFlow<HomeUiState> =
        attempts
            .combine(day) { _, jour -> jour }
            .flatMapLatest { date ->
                // Les parentheses portent le `.map` sur les deux branches.
                (if (date == null) getDaySummary() else getDaySummary(date))
                    .map<_, HomeUiState> { HomeUiState.Content(it) }
                    // `catch` dans le flatMapLatest : seul le flux interne se termine, et
                    // « Reessayer » relance. Dehors, `stateIn` resterait bloque sur Error.
                    .catch { emit(HomeUiState.Error) }
            }
            // Les photos se greffent apres coup, sans retarder les plats.
            .combine(presentation.photos()) { state, photos ->
                if (state is HomeUiState.Content) state.copy(photos = photos) else state
            }
            .flowOn(dispatchers.default)
            .stateIn(
                scope = viewModelScope,
                // Cinq secondes : une rotation ne relit pas la base, un ecran quitte
                // n'ecoute plus.
                started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS),
                initialValue = HomeUiState.Loading,
            )

    /**
     * Le plat à remettre si l'on annule. La suppression part tout de suite : différée, elle
     * se perdrait avec un processus tué.
     */
    private val undoable = MutableStateFlow<Dish?>(null)

    private val nameTaken = MutableStateFlow(false)

    val pendingUndo: StateFlow<Dish?> = undoable.asStateFlow()

    /**
     * Répond à la suggestion de l'état, pas à celle de l'écran (une pesée a pu la changer).
     * `null` : rien à accepter.
     */
    fun onAdjustment(response: AdjustmentResponse) {
        val shown = suggestion.value ?: return
        viewModelScope.launch { adjustment.respond(response, shown) }
    }

    /** Le jour affiché, `null` pour aujourd'hui, connu avant la lecture du journal. */
    val selectedDay: StateFlow<LocalDate?> = day

    /**
     * Change le jour affiché ; `null` revient à aujourd'hui. Le port décide de ranger
     * `null` pour la pastille d'aujourd'hui.
     */
    fun onSelectDay(date: LocalDate?) {
        selected.select(date)
    }

    /** Relit le journal après un échec. */
    fun retry() {
        attempts.update { it + 1 }
    }

    /**
     * Supprime le plat entier, tout de suite ; `RestoreDish` le remet si la barre est
     * touchée.
     */
    fun onDeleteDish(dish: Dish) {
        viewModelScope.launch {
            runCatching { gestures.deleteDish(dish.id) }
                // Pas d'annulation a proposer sur un echec : rien n'a ete supprime.
                .onSuccess { undoable.value = dish }
        }
    }

    /**
     * Met le plat en favori sous ce nom, ou l'en retire (`null`). Un nom pris remonte dans
     * [favoriteNameTaken].
     */
    fun onToggleFavorite(dish: Dish, name: String?) {
        nameTaken.value = false
        viewModelScope.launch {
            val outcome = runCatching { gestures.toggleFavorite(dish, name) }.getOrNull()
            nameTaken.value = outcome is FavoriteOutcome.NameTaken
        }
    }

    /** Le nom proposé était déjà pris : l'écran le dit et laisse corriger. */
    val favoriteNameTaken: StateFlow<Boolean> get() = nameTaken.asStateFlow()

    fun onDismissFavoriteError() {
        nameTaken.value = false
    }

    fun onUndo() {
        val dish = undoable.value ?: return
        undoable.value = null
        viewModelScope.launch { runCatching { gestures.restoreDish(dish) } }
    }

    /** La fenêtre d'annulation est passée. Le plat cesse d'être rattrapable. */
    fun onUndoExpired() {
        undoable.value = null
    }

    /** Le jour de la dernière copie, jusqu'à ce que l'écran l'ait dit. */
    private val copie = MutableStateFlow<LocalDate?>(null)

    val copiedTo: StateFlow<LocalDate?> = copie.asStateFlow()

    /**
     * Recopie un plat sur un autre jour sans quitter celui qu'on regarde. La photo ne suit
     * pas. Seul un succès s'annonce.
     */
    fun onCopyDish(dish: DishId, date: LocalDate) {
        viewModelScope.launch {
            runCatching { gestures.copyDish(dish, date) }
                .getOrNull()
                ?.let { copie.value = date }
        }
    }

    /** Le bandeau est passé : il n'y a plus de nouvelle à donner. */
    fun onCopyShown() {
        copie.value = null
    }

    private companion object {
        const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
    }
}
