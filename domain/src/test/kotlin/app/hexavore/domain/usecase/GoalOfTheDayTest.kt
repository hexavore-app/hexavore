package app.hexavore.domain.usecase

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.GoalId
import app.hexavore.domain.goal.GoalOrigin
import app.hexavore.domain.goal.GoalStrategy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * **Une journée est comparée à l'objectif actif ce jour-là**, pas à celui d'aujourd'hui.
 * Lire l'objectif courant marche tant qu'on n'en change jamais.
 */
class GoalOfTheDayTest {
    private val diary = InMemoryDiaryRepository()

    @Test
    fun `une journee passee garde l objectif de son epoque`() = runTest {
        val goals = InMemoryGoals(listOf(ancien, courant))

        val mai = summaryOn(MI_MAI, goals)
        val juillet = summaryOn(MI_JUILLET, goals)

        assertEquals(2_500.0, mai.goal?.kcal, "le 15 mai relevait de l ancien objectif")
        assertEquals(2_200.0, juillet.goal?.kcal, "le 15 juillet releve du nouveau")
    }

    @Test
    fun `le jour du changement appartient au nouvel objectif`() = runTest {
        // Debut inclus, fin exclue.
        val summary = summaryOn(PREMIER_JUIN, InMemoryGoals(listOf(ancien, courant)))

        assertEquals(2_200.0, summary.goal?.kcal)
    }

    @Test
    fun `une journee anterieure au premier objectif n en a aucun`() = runTest {
        // Avant le premier objectif : `null`, et l'accueil montre les totaux sans jauge.
        val summary = summaryOn(LocalDate.of(2025, 12, 31), InMemoryGoals(listOf(courant)))

        assertNull(summary.goal)
    }

    @Test
    fun `sans aucun objectif, la journee reste lisible`() = runTest {
        // Avant l'onboarding, les totaux restent exacts.
        val summary = summaryOn(MI_JUILLET, InMemoryGoals())

        assertNull(summary.goal)
        assertEquals(MI_JUILLET, summary.date)
    }

    @Test
    fun `une journee anterieure au premier objectif le sait`() = runTest {
        // Une journee anterieure au premier objectif n'invite pas a refaire l'onboarding.
        val summary = summaryOn(LocalDate.of(2025, 12, 31), InMemoryGoals(listOf(courant)))

        assertTrue(summary.beforeFirstGoal)
    }

    @Test
    fun `sans aucun objectif, rien ne precede rien`() = runTest {
        // L'invitation reste juste ici : il n'y a vraiment pas d'objectif a comparer.
        assertFalse(summaryOn(MI_JUILLET, InMemoryGoals()).beforeFirstGoal)
    }

    @Test
    fun `une journee couverte par un objectif ne precede rien`() = runTest {
        assertFalse(summaryOn(MI_MAI, InMemoryGoals(listOf(ancien, courant))).beforeFirstGoal)
        assertFalse(summaryOn(MI_JUILLET, InMemoryGoals(listOf(ancien, courant))).beforeFirstGoal)
    }

    @Test
    fun `remplacer un objectif clot le precedent au lieu de l ecraser`() = runTest {
        // Au plus un objectif actif ; l'ancien garde sa periode.
        val goals = InMemoryGoals(listOf(ancien.copy(endedAt = null)))

        goals.replace(courant)

        assertEquals(2, goals.all.size, "l ancien objectif a ete ecrase au lieu d etre clos")
        assertEquals(PREMIER_JUIN, goals.all.first { it.id == ancien.id }.endedAt)
        assertEquals(2_500.0, summaryOn(MI_MAI, goals).goal?.kcal)
    }

    private suspend fun summaryOn(date: LocalDate, goals: InMemoryGoals) =
        GetDaySummary(diary, goals, FixedClock.atNoon(date))(date).first()

    private val ancien = goal("g-ancien", DEBUT_ANNEE, PREMIER_JUIN, kcal = 2_500.0)
    private val courant = goal("g-courant", PREMIER_JUIN, null, kcal = 2_200.0)

    private fun goal(id: String, from: LocalDate, to: LocalDate?, kcal: Double) = Goal(
        id = GoalId(id),
        startedAt = from,
        endedAt = to,
        origin = GoalOrigin.CALCULATED,
        strategy = GoalStrategy.LOSE,
        daily = DailyGoal(kcal = kcal, protein = 144.0, carbs = 312.0, sugars = 63.0, fat = 70.0, fiber = 35.0),
    )

    private companion object {
        val DEBUT_ANNEE: LocalDate = LocalDate.of(2026, 1, 1)
        val MI_MAI: LocalDate = LocalDate.of(2026, 5, 15)
        val PREMIER_JUIN: LocalDate = LocalDate.of(2026, 6, 1)
        val MI_JUILLET: LocalDate = LocalDate.of(2026, 7, 15)
    }
}
