package app.hexavore.domain.progress

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Ce que rapporte un palier, et le moment exact ou il tombe. */
internal class BadgeTest {
    @Test
    fun `la recompense suit le seuil, a un prix par famille`() {
        assertEquals(70, Badge.STREAK_7.reward)
        assertEquals(100, Badge.DISHES_50.reward)
        assertEquals(60, Badge.PERFECT_3.reward)
        assertEquals(25, Badge.FIRST_SCAN.reward)
    }

    @Test
    fun `une serie tombe le jour ou elle atteint son seuil, pas avant`() {
        assertFalse(Tally(bestStreak = 6).reaches(Badge.STREAK_7))
        assertTrue(Tally(bestStreak = 7).reaches(Badge.STREAK_7))
    }

    @Test
    fun `un volume tombe au plat qui atteint son seuil, pas avant`() {
        assertFalse(Tally(dishes = 49).reaches(Badge.DISHES_50))
        assertTrue(Tally(dishes = 50).reaches(Badge.DISHES_50))
    }

    @Test
    fun `une serie parfaite tombe le jour ou elle atteint son seuil, pas avant`() {
        assertFalse(Tally(bestPerfectStreak = 2).reaches(Badge.PERFECT_3))
        assertTrue(Tally(bestPerfectStreak = 3).reaches(Badge.PERFECT_3))
    }

    @Test
    fun `chaque compte ne sert qu'a sa famille`() {
        val tally = Tally(bestStreak = 500, dishes = 0, bestPerfectStreak = 0)

        assertTrue(tally.reaches(Badge.STREAK_365))
        assertFalse(tally.reaches(Badge.DISHES_10))
        assertFalse(tally.reaches(Badge.PERFECT_1))
    }

    @Test
    fun `une decouverte ne tombe que si elle a ete faite`() {
        val tally = Tally(discovered = setOf(Badge.FIRST_PHOTO))

        assertTrue(tally.reaches(Badge.FIRST_PHOTO))
        assertFalse(tally.reaches(Badge.FIRST_SCAN))
    }
}
