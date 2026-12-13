package app.hexavore.domain.usecase

import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.goal.GoalGuard
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** Une échéance devance le rythme sain quand elle tombe avant la date atteignable, pas le jour même. */
internal class GoalPlanPaceTest {
    private val atteignable = LocalDate.of(2027, 3, 1)
    private val plan = GoalPlan(
        goal = DailyGoal(kcal = 1_800.0, protein = 120.0, carbs = 200.0, sugars = 50.0, fat = 60.0, fiber = 25.0),
        tdee = 2_400.0,
        guardsApplied = setOf(GoalGuard.SPEED),
        reachableOn = atteignable,
        carbsBelowMinimum = false,
    )

    @Test
    fun `une date avant la date atteignable la devance`() {
        assertTrue(plan.outpaces(atteignable.minusDays(1)))
    }

    @Test
    fun `la date atteignable elle-meme ne la devance pas`() {
        assertFalse(plan.outpaces(atteignable))
    }

    @Test
    fun `sans garde-fou ni date, rien ne devance`() {
        assertFalse(plan.copy(reachableOn = null).outpaces(atteignable.minusDays(1)))
        assertFalse(plan.outpaces(null))
    }
}
