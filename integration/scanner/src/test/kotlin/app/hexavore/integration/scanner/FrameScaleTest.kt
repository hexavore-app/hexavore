package app.hexavore.integration.scanner

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** La réduction de la trame, éprouvable sans caméra. */
class FrameScaleTest {
    private val bound = 720

    @Test
    fun `une trame plus petite que la borne n est pas agrandie`() {
        // Jamais d'agrandissement.
        assertEquals(1f, frameScale(width = 640, height = 480, maxSide = bound))
    }

    @Test
    fun `le cote long est ramene a la borne`() {
        assertEquals(0.375f, frameScale(width = 1920, height = 1080, maxSide = bound))
    }

    @Test
    fun `le cote long est le plus grand des deux, pas la largeur`() {
        // Le cote long, en hauteur ici.
        assertEquals(0.375f, frameScale(width = 1080, height = 1920, maxSide = bound))
    }
}
