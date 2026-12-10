package app.hexavore.core.designsystem.component

import app.hexavore.core.designsystem.theme.Motion
import app.hexavore.core.designsystem.theme.Timing
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Combien de temps une célébration reste à l'écran. */
class CelebrationTest {
    @Test
    fun `animee, elle dure sept entrees de contenu`() {
        assertEquals(1_400L, celebrationMillis(Motion.Standard.contentEnterMillis))
    }

    @Test
    fun `sans animations, elle reste le temps d etre lue`() {
        // Sans animations, le temps de lire, pas zero.
        assertEquals(Timing.CELEBRATION_READING_MILLIS, celebrationMillis(Motion.None.contentEnterMillis))
    }

    @Test
    fun `le temps de lecture ne se compte pas en images`() {
        // Entre deux secondes et la fenetre d'annulation.
        assertTrue(Timing.CELEBRATION_READING_MILLIS >= 2_000L)
        assertTrue(Timing.CELEBRATION_READING_MILLIS <= Timing.UNDO_WINDOW_MILLIS)
    }
}
