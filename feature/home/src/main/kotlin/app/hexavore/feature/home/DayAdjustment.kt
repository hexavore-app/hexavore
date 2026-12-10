package app.hexavore.feature.home

import app.hexavore.domain.goal.AdjustmentSuggestion
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.usecase.AdjustmentResponse
import app.hexavore.domain.usecase.ObserveUnitSystem
import app.hexavore.domain.usecase.RespondToAdjustment
import app.hexavore.domain.usecase.SuggestGoalAdjustment
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** La carte d'adaptation hebdomadaire : ce qu'elle propose et ce qu'on lui répond. */
class DayAdjustment @Inject constructor(
    private val suggest: SuggestGoalAdjustment,
    // `respondTo` et non `respond` : sinon la methode `respond` s'appellerait elle-meme.
    private val respondTo: RespondToAdjustment,
    // L'unite dans laquelle la carte parle.
    private val observeUnits: ObserveUnitSystem,
) {
    fun suggestion(): Flow<AdjustmentSuggestion?> = suggest()

    fun units(): Flow<UnitSystem> = observeUnits()

    suspend fun respond(response: AdjustmentResponse, shown: AdjustmentSuggestion) = respondTo(response, shown)
}
