package app.hexavore.domain.progress

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** Ce qui pousse : l'étape suit le niveau, l'état suit la série. */
internal class GrowthTest {
    @Test
    fun `chaque etape commence a son niveau, et pas avant`() {
        Growth.STAGE_LEVELS.forEachIndexed { stage, level ->
            assertEquals(stage, Growth.stageOf(levelNumber(level)), "niveau $level")
            if (stage > 0) assertEquals(stage - 1, Growth.stageOf(levelNumber(level - 1)), "niveau ${level - 1}")
        }
    }

    @Test
    fun `au-dela du dernier palier, l'etape reste la derniere`() {
        assertEquals(Growth.STAGE_LEVELS.lastIndex, Growth.stageOf(levelNumber(60)))
    }

    @Test
    fun `l'etape suivante se dit par son niveau, et la derniere n'en a pas`() {
        assertEquals(Growth.STAGE_LEVELS[1], Growth.nextStageLevel(0))
        assertNull(Growth.nextStageLevel(Growth.STAGE_LEVELS.lastIndex))
    }

    @Test
    fun `un journal vide ne fane pas, rien n'a encore pousse`() {
        assertEquals(Vitality.FLOURISHING, Vitality.of(loggingRun(emptySet(), LUNDI)))
    }

    @Test
    fun `une serie cassee fane`() {
        assertEquals(Vitality.WILTED, Vitality.of(loggingRun(setOf(LUNDI), today = LUNDI.plusDays(3))))
    }

    @Test
    fun `reprendre apres une cassure se remet, quelques jours`() {
        val repris = setOf(LUNDI) + days(from = LUNDI.plusDays(3), count = Vitality.RECOVERY_DAYS)
        val today = LUNDI.plusDays(3L + Vitality.RECOVERY_DAYS - 1)

        assertEquals(Vitality.RECOVERING, Vitality.of(loggingRun(repris, today)))
        assertEquals(Vitality.FLOURISHING, Vitality.of(loggingRun(repris + today.plusDays(1), today.plusDays(1))))
    }

    @Test
    fun `une premiere serie ne passe pas par la reprise`() {
        assertEquals(Vitality.FLOURISHING, Vitality.of(loggingRun(setOf(LUNDI), today = LUNDI)))
    }

    @Test
    fun `un jour couvert par un joker ne fane pas`() {
        // Sept jours notes gagnent un joker, qui gele le huitieme, vide.
        val semaine = days(from = LUNDI, count = 7)

        assertEquals(Vitality.FLOURISHING, Vitality.of(loggingRun(semaine, today = LUNDI.plusDays(8))))
    }

    private fun levelNumber(number: Int): Level = Level.of(Level.thresholdOf(number))

    private fun days(from: LocalDate, count: Int): Set<LocalDate> =
        (0 until count).map { from.plusDays(it.toLong()) }.toSet()

    private companion object {
        val LUNDI: LocalDate = LocalDate.of(2026, 3, 2)
    }
}
