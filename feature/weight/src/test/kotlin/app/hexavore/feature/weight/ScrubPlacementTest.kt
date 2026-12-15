package app.hexavore.feature.weight

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** La bulle de la pesée choisie se pose à côté de sa ligne, sans jamais sortir de la courbe. */
class ScrubPlacementTest {
    @Test
    fun `a droite de la ligne quand la place y est`() {
        assertEquals(108, ScrubPlacement.bubbleLeft(lineX = 100, bubbleWidth = 200, chartWidth = 1000, gap = 8))
    }

    @Test
    fun `de l autre cote pres du bord droit`() {
        assertEquals(692, ScrubPlacement.bubbleLeft(lineX = 900, bubbleWidth = 200, chartWidth = 1000, gap = 8))
    }

    @Test
    fun `jamais hors de la courbe, meme trop etroite`() {
        assertEquals(0, ScrubPlacement.bubbleLeft(lineX = 100, bubbleWidth = 250, chartWidth = 300, gap = 8))
    }
}
