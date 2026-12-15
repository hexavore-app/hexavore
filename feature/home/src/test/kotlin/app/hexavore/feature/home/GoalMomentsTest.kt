package app.hexavore.feature.home

import app.hexavore.domain.diary.DaySummary
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.MacroTotals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** Ce qui luit sur l'hexagone : seulement ce qui vient d'être atteint, une fois par journée. */
class GoalMomentsTest {
    @Test
    fun `une cible qui entre dans sa fourchette luit`() {
        assertEquals(
            GoalMoment(setOf(Macro.PROTEIN), perfect = false),
            freshMoment(listOf("CALORIES"), listOf("CALORIES", "PROTEIN")),
        )
    }

    @Test
    fun `une journee qui devient parfaite fait passer le trait d or`() {
        val moment =
            freshMoment(listOf("CALORIES"), resume(setOf(Macro.CALORIES, Macro.PROTEIN), parfaite = true).reachedKeys())

        assertEquals(GoalMoment(setOf(Macro.PROTEIN), perfect = true), moment)
    }

    @Test
    fun `rien de neuf, rien ne luit`() {
        assertNull(freshMoment(listOf("CALORIES", "PERFECT"), listOf("CALORIES", "PERFECT")))
    }

    @Test
    fun `ce qui sort puis revient ne luit pas deux fois`() {
        // Ce qui a ete vu s'accumule : la sortie ne l'efface pas.
        val vu = listOf("PROTEIN")
        assertNull(freshMoment(vu, emptyList()))
        assertNull(freshMoment(vu, listOf("PROTEIN")))
    }

    private fun resume(atteintes: Set<Macro>, parfaite: Boolean) = DaySummary(
        date = LocalDate.of(2026, 12, 15),
        zone = ZoneOffset.UTC,
        goal = null,
        totals = MacroTotals.of(emptyList()),
        dishes = emptyList(),
        inRange = atteintes,
        perfect = parfaite,
    )
}
