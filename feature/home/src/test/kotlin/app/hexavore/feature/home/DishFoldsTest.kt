package app.hexavore.feature.home

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.core.testing.SampleDiary
import app.hexavore.domain.diary.DishSummary
import app.hexavore.domain.usecase.GetDaySummary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** Un plat supprimé se replie à sa place, et revient à sa place s'il est rattrapé. */
class DishFoldsTest {
    private val plats: List<DishSummary> = runBlocking {
        GetDaySummary(InMemoryDiaryRepository(SampleDiary.day(JOUR)), InMemoryGoals(), FixedClock.atNoon(JOUR))()
            .first()
            .dishes
    }

    @Test
    fun `au premier affichage, rien ne se deplie`() {
        val montres = DishFolds().update(plats)

        assertTrue(montres.all { it.state.currentState && it.state.targetState })
    }

    @Test
    fun `un plat supprime reste a son rang, en train de se replier`() {
        val folds = DishFolds()
        folds.update(plats)
        val parti = plats[1]

        val montres = folds.update(plats - parti)

        assertEquals(plats.map { it.dish.id }, montres.map { it.dish.dish.id })
        assertEquals(listOf(true, false, true).take(plats.size), montres.map { it.state.targetState }.take(3))
    }

    @Test
    fun `annuler fait revenir le plat, qui se deplie`() {
        val folds = DishFolds()
        folds.update(plats)
        folds.update(plats - plats[1])

        val montres = folds.update(plats)

        assertTrue(montres.all { it.state.targetState })
    }

    @Test
    fun `un plat qui arrive apres le premier affichage se deplie`() {
        val folds = DishFolds()
        folds.update(plats.dropLast(1))

        val neuf = folds.update(plats).last()

        assertEquals(false, neuf.state.currentState)
        assertEquals(true, neuf.state.targetState)
    }

    private companion object {
        val JOUR: LocalDate = LocalDate.of(2026, 12, 15)
    }
}
