package app.hexavore.domain.progress

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Les niveaux : 0, 100, 300, 600 points... chaque marche est plus haute de 100. */
internal class LevelTest {
    @Test
    fun `les seuils montent d'une marche de plus a chaque niveau`() {
        assertEquals(listOf(0L, 0L, 100L, 300L, 600L, 1_000L), (0..5).map(Level::thresholdOf))
    }

    @Test
    fun `zero point, c'est le niveau 1 au pied de sa marche`() {
        assertEquals(Level(number = 1, pointsInto = 0, pointsToNext = 100), Level.of(0))
    }

    @Test
    fun `un point sous le seuil reste au niveau d'en dessous`() {
        assertEquals(Level(number = 2, pointsInto = 199, pointsToNext = 200), Level.of(299))
    }

    @Test
    fun `le seuil atteint ouvre le niveau`() {
        assertEquals(Level(number = 3, pointsInto = 0, pointsToNext = 300), Level.of(300))
    }

    @Test
    fun `loin dans les niveaux, le compte reste juste`() {
        // 45 * 44 * 50 = 99 000 : le niveau 45 commence la.
        assertEquals(Level(number = 45, pointsInto = 1_000, pointsToNext = 4_500), Level.of(100_000))
    }

    @Test
    fun `des points negatifs ne font pas descendre sous le niveau 1`() {
        assertEquals(Level.of(0), Level.of(-50))
    }

    @Test
    fun `la jauge dit la part de la marche deja montee`() {
        assertEquals(0.25f, Level.of(150).fraction)
    }
}
