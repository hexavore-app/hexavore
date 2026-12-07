package app.hexavore.domain.goal

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * La répartition des calories, et l'ordre dans lequel elle cède quand il ne reste pas
 * 100 g de glucides : les lipides d'abord (jusqu'à 0,6 g/kg), puis les protéines
 * (jusqu'à 1,4 g/kg du poids cible), les fibres jamais.
 */
internal class MacroDistributionPolicyTest {
    @Test
    fun `une ration ordinaire se repartit sans rien ceder`() {
        val distribution = MacroDistributionPolicy.distribute(2000.0, GoalStrategy.LOSE, 80.0, 70.0)

        assertEquals(
            DailyGoal(kcal = 2000.0, protein = 126.0, carbs = 234.0, sugars = 50.0, fat = 56.0, fiber = 28.0),
            distribution.goal,
        )
        assertFalse(distribution.carbsBelowMinimum)
    }

    @Test
    fun `cent grammes de glucides tout juste suffisent, rien ne cede`() {
        val goal = MacroDistributionPolicy.distribute(1500.0, GoalStrategy.GAIN, 50.0, 75.0).goal

        assertEquals(100.0, goal.carbs)
        assertEquals(50.0, goal.fat)
    }

    @Test
    fun `les lipides cedent les premiers, jusqu'a leur plancher`() {
        val goal = MacroDistributionPolicy.distribute(1450.0, GoalStrategy.GAIN, 50.0, 75.0).goal

        assertEquals(30.0, goal.fat, "0,6 g par kg de poids actuel")
        assertEquals(150.0, goal.protein, "les proteines n'ont pas eu a ceder")
        assertEquals(133.0, goal.carbs)
    }

    @Test
    fun `si les lipides rendent tout juste cent grammes, les proteines ne cedent pas`() {
        val goal = MacroDistributionPolicy.distribute(1429.0, GoalStrategy.GAIN, 70.0, 75.0).goal

        assertEquals(100.0, goal.carbs)
        assertEquals(150.0, goal.protein)
    }

    @Test
    fun `les proteines cedent ensuite, jusqu'a 1,4 g par kg du poids cible`() {
        val distribution = MacroDistributionPolicy.distribute(1200.0, GoalStrategy.GAIN, 50.0, 75.0)

        assertEquals(105.0, distribution.goal.protein)
        assertEquals(115.0, distribution.goal.carbs)
        assertFalse(distribution.carbsBelowMinimum)
    }

    @Test
    fun `tout juste cent grammes apres avoir tout cede, ce n'est pas un manque`() {
        assertFalse(MacroDistributionPolicy.distribute(1138.0, GoalStrategy.GAIN, 50.0, 75.0).carbsBelowMinimum)
        assertTrue(MacroDistributionPolicy.distribute(1134.0, GoalStrategy.GAIN, 50.0, 75.0).carbsBelowMinimum)
    }

    @Test
    fun `une ration trop basse le dit, et les fibres gardent leur plancher`() {
        val distribution = MacroDistributionPolicy.distribute(800.0, GoalStrategy.GAIN, 50.0, 75.0)

        assertTrue(distribution.carbsBelowMinimum)
        assertEquals(25.0, distribution.goal.fiber)
        assertEquals(15.0, distribution.goal.carbs)
    }
}
