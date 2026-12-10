package app.hexavore.domain.usecase

import app.hexavore.domain.goal.AdjustmentSettings
import app.hexavore.domain.goal.AdjustmentSuggestion
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.GoalId
import app.hexavore.domain.goal.GoalOrigin
import app.hexavore.domain.goal.Goals
import app.hexavore.domain.identity.IdGenerator
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/** Les trois issues d'une carte de suggestion.
 *
 */
enum class AdjustmentResponse {
    /** Écrit une nouvelle version de l'objectif. */
    ACCEPT,

    /** N'écrit rien. La suggestion revient dans deux semaines. */
    IGNORE,

    /** N'écrit rien. Désactive l'adaptation. */
    STOP,
}

/**
 * Répondre à une suggestion : accepter, ignorer ou arrêter. Seul *accepter* écrit un
 * objectif, et il ouvre une version ([Goals.replace]) : même cap, six chiffres nouveaux,
 * origine [GoalOrigin.ADJUSTMENT].
 */
class RespondToAdjustment(
    private val goals: Goals,
    private val settings: AdjustmentSettings,
    private val ids: IdGenerator,
    private val clock: Clock,
) {
    suspend operator fun invoke(response: AdjustmentResponse, suggestion: AdjustmentSuggestion) {
        val today = clock.today()

        when (response) {
            AdjustmentResponse.ACCEPT -> accept(suggestion, today)
            AdjustmentResponse.IGNORE -> settings.ignored(today)
            AdjustmentResponse.STOP -> settings.stop()
        }
    }

    /**
     * L'objectif d'abord, le réglage ensuite : un échec n'impose pas deux semaines de
     * silence pour rien.
     */
    private suspend fun accept(suggestion: AdjustmentSuggestion, today: LocalDate) {
        val current = goals.observeCurrent().first() ?: return

        goals.replace(
            Goal(
                id = GoalId(ids.next()),
                startedAt = today,
                origin = GoalOrigin.ADJUSTMENT,
                strategy = current.strategy,
                targetWeightKg = current.targetWeightKg,
                targetDate = current.targetDate,
                daily = suggestion.proposed,
            ),
        )
        settings.accepted(today)
    }
}
