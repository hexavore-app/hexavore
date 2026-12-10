package app.hexavore.feature.weight

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.goal.AdjustmentSuggestion
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.profile.WeightEntry
import app.hexavore.domain.time.Clock
import app.hexavore.domain.usecase.AdjustmentResponse
import app.hexavore.domain.usecase.GetWeightTrend
import app.hexavore.domain.usecase.RespondToAdjustment
import app.hexavore.domain.usecase.SuggestGoalAdjustment
import app.hexavore.domain.usecase.TrendPoint
import app.hexavore.domain.usecase.WeightTrend
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Le journal de poids.
 */
@HiltViewModel
internal class WeightViewModel @Inject constructor(
    getWeightTrend: GetWeightTrend,
    readings: ProfileReadings,
    suggestGoalAdjustment: SuggestGoalAdjustment,
    private val gestures: WeighingGestures,
    private val respondToAdjustment: RespondToAdjustment,
    private val clock: Clock,
    private val trendDisplay: TrendDisplay,
) : ViewModel() {
    val uiState: StateFlow<WeightUiState> = combine<WeightTrend, UnitSystem, Double?, Boolean, WeightUiState>(
        getWeightTrend(),
        readings.units(),
        readings.height(),
        trendDisplay.observe(),
    ) {
            trend,
            units,
            heightCm,
            trendShown,
        ->
        WeightUiState.Loaded(trend, clock.today(), units, trendShown, heightCm)
    }
        // Un echec n'est pas un journal vide.
        .catch { emit(WeightUiState.Error) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS),
            initialValue = WeightUiState.Loading,
        )

    /**
     * La correction proposée, ou `null`, hors de [uiState] : les deux échouent
     * indépendamment.
     */
    val suggestion: StateFlow<AdjustmentSuggestion?> = suggestGoalAdjustment()
        .catch { emit(null) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS),
            initialValue = null,
        )

    /** Répond à la suggestion de l'état, pas à celle de l'écran, qui a pu périmer. */
    fun onAdjustment(response: AdjustmentResponse) {
        val shown = suggestion.value ?: return
        viewModelScope.launch { respondToAdjustment(response, shown) }
    }

    /** Le jour proposé par défaut dans la boîte de saisie. */
    fun today(): LocalDate = clock.today()

    fun onRecord(date: LocalDate, weightKg: Double) {
        viewModelScope.launch { gestures.record(WeightEntry(date, weightKg)) }
    }

    /** La pesée qu'on vient de retirer, tant que la barre d'annulation peut la rendre. */
    private val retired = MutableStateFlow<WeightEntry?>(null)

    val undoable: StateFlow<WeightEntry?> = retired.asStateFlow()

    /** Retire la pesée tout de suite ; la barre la rend. */
    fun onDelete(point: TrendPoint) {
        val entry = WeightEntry(point.date, point.weightKg)
        viewModelScope.launch {
            runCatching { gestures.delete(entry.date) }.onSuccess { retired.value = entry }
        }
    }

    fun onUndo() {
        val entry = retired.value ?: return
        retired.value = null
        viewModelScope.launch { runCatching { gestures.restore(entry) } }
    }

    /** La fenêtre d'annulation est passée : la pesée cesse d'être rattrapable. */
    fun onUndoExpired() {
        retired.value = null
    }

    /** La case sous la courbe, retenue. Un échec d'écriture la laisse où elle était. */
    fun onTrendShown(shown: Boolean) {
        viewModelScope.launch { runCatching { trendDisplay.show(shown) } }
    }

    private companion object {
        const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
    }
}

/** Ce que l'écran affiche. */
internal sealed interface WeightUiState {
    data object Loading : WeightUiState

    /** La lecture n'a pas abouti, distinct d'un journal vide. */
    data object Error : WeightUiState

    data class Loaded(
        val trend: WeightTrend,
        val today: LocalDate,
        /** Le système d'unités : la courbe et la saisie le suivent, la base garde ses kilogrammes. */
        val units: UnitSystem,
        /** La tendance est-elle tracée ? Allumée par défaut, et retenue. */
        val trendShown: Boolean = true,
        /**
         * La taille du profil, pour juger une pesée. `null` : les bornes de toutes les
         * tailles.
         */
        val heightCm: Double? = null,
    ) : WeightUiState {
        /** `true` quand aucune pesée n'a jamais été notée. */
        val empty: Boolean get() = trend.points.isEmpty()

        /** `true` avec une seule pesée : la courbe en demande deux. */
        val curveMissing: Boolean get() = trend.points.size == 1
    }
}
