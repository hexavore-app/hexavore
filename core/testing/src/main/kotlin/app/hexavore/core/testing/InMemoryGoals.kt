package app.hexavore.core.testing

import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.GoalId
import app.hexavore.domain.goal.GoalOrigin
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.goal.Goals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/**
 * L'historique des objectifs en mémoire. [replace] clôt vraiment l'objectif courant : au
 * plus un actif.
 */
class InMemoryGoals(initial: List<Goal> = emptyList(), var failure: Boolean = false) : Goals {
    private val goals = MutableStateFlow(initial)

    /** Ce que l'historique contient, pour qu'un test l'affirme sans passer par un flux. */
    val all: List<Goal> get() = goals.value

    override fun observeGoalOn(date: LocalDate): Flow<Goal?> = goals.map { history ->
        failIfBroken()
        // Le plus recent, si l'invariant etait casse.
        history.filter { it.coversOn(date) }.maxByOrNull { it.startedAt }
    }

    override fun observeCurrent(): Flow<Goal?> = goals.map { history ->
        failIfBroken()
        history.firstOrNull { it.active }
    }

    /** Toutes les versions, la plus recente d'abord -- l'ordre que le vrai rend. */
    override fun observeAll(): Flow<List<Goal>> = goals.map { history ->
        failIfBroken()
        history.sortedByDescending { it.startedAt }
    }

    override suspend fun replace(goal: Goal) {
        failIfBroken()
        goals.value = goals.value.map { if (it.active) it.copy(endedAt = goal.startedAt) else it } + goal
    }

    private fun failIfBroken() {
        if (failure) error("Objectifs illisibles")
    }

    companion object {
        /**
         * Un objectif de maintien (2 000 kcal, 70 kg) cohérent avec les règles de calcul,
         * pour les tests qui en veulent un sans que ses chiffres comptent.
         */
        fun maintenance(from: LocalDate): Goal = Goal(
            id = GoalId("goal-maintien"),
            startedAt = from,
            origin = GoalOrigin.CALCULATED,
            strategy = GoalStrategy.MAINTAIN,
            daily = DailyGoal(
                kcal = 2000.0,
                protein = 112.0,
                carbs = 223.0,
                sugars = 50.0,
                fat = 67.0,
                fiber = 28.0,
            ),
        )
    }
}
