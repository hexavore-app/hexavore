package app.hexavore.feature.home

import app.hexavore.feature.home.tour.TourStep
import app.hexavore.feature.home.tour.hidesKeyWarning
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * L'alerte rouge se tait pendant le tour, sauf à la dernière étape sans clé, qui
 * l'explique.
 */
class TourWarningTest {
    @Test
    fun `les etapes qui presentent les gestes taisent le rouge`() {
        assertTrue(TourStep.DESCRIBE.hidesKeyWarning())
        assertTrue(TourStep.PHOTO.hidesKeyWarning())
        assertTrue(TourStep.AI.hidesKeyWarning())
    }

    @Test
    fun `la derniere etape sans cle montre le rouge qu elle explique`() {
        assertFalse(TourStep.DEGRADED.hidesKeyWarning())
    }

    @Test
    fun `hors du tour, rien ne change`() {
        assertFalse(null.hidesKeyWarning())
    }
}
