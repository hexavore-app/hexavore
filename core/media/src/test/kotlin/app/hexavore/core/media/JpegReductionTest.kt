package app.hexavore.core.media

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** La géométrie de la réduction, seule part qui tienne sur la JVM. */
class JpegReductionTest {
    @Test
    fun `une image deja petite ne se reduit pas`() {
        assertEquals(1, sampleSizeFor(800, 600))
        assertEquals(800 to 600, scaledSizeFor(800, 600))
    }

    @Test
    fun `le cote long decide, quelle que soit l orientation`() {
        // C'est le cote long qui compte.
        assertEquals(sampleSizeFor(4000, 3000), sampleSizeFor(3000, 4000))
        assertEquals(1024 to 768, scaledSizeFor(4000, 3000))
        assertEquals(768 to 1024, scaledSizeFor(3000, 4000))
    }

    @Test
    fun `l echantillonnage ne descend jamais sous la cible`() {
        // Le decodage laisse de quoi reduire.
        listOf(1200, 2048, 3000, 4032, 8000).forEach { longSide ->
            val sample = sampleSizeFor(longSide, longSide / 2)
            assertTrue(longSide / sample >= LONG_SIDE_PX, "$longSide / $sample tombe sous la cible")
        }
    }

    @Test
    fun `l echantillonnage est une puissance de deux`() {
        // Une puissance de deux.
        listOf(1024, 1500, 2048, 4032, 12000).forEach { longSide ->
            val sample = sampleSizeFor(longSide, longSide)
            assertEquals(0, sample and (sample - 1), "$sample n est pas une puissance de deux")
        }
    }

    @Test
    fun `les proportions sont gardees`() {
        val (width, height) = scaledSizeFor(4032, 3024)

        assertEquals(LONG_SIDE_PX, width)
        // 4032 / 3024 = 4/3, donc 1024 / 768.
        assertEquals(768, height)
    }

    @Test
    fun `un cote court minuscule ne devient jamais nul`() {
        // 4000 x 1 : la hauteur ne tombe pas a zero.
        val (_, height) = scaledSizeFor(4000, 1)

        assertTrue(height >= 1, "une hauteur nulle ferait echouer la mise a l echelle")
    }

    @Test
    fun `une image vide ne fait pas diviser par zero`() {
        assertEquals(1, sampleSizeFor(0, 0))
        assertEquals(0 to 0, scaledSizeFor(0, 0))
    }
}
