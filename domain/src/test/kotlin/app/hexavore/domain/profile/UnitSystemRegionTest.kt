package app.hexavore.domain.profile

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Le système d'unités de départ, déduit de la région de la première langue du système. */
class UnitSystemRegionTest {
    @Test
    fun `les Etats-Unis, le Liberia et la Birmanie partent en imperial`() {
        listOf("en-US", "es-US", "en-LR", "my-MM").forEach { tag ->
            assertEquals(UnitSystem.IMPERIAL, UnitSystem.ofRegion(listOf(tag)), tag)
        }
    }

    @Test
    fun `le reste du monde, Royaume-Uni compris, part en metrique`() {
        listOf("fr-FR", "en-GB", "fr-CA", "en-CA", "de-DE").forEach { tag ->
            assertEquals(UnitSystem.METRIC, UnitSystem.ofRegion(listOf(tag)), tag)
        }
    }

    @Test
    fun `seule la premiere langue compte`() {
        assertEquals(UnitSystem.METRIC, UnitSystem.ofRegion(listOf("fr-FR", "en-US")))
    }

    @Test
    fun `sans region ni langue, le metrique`() {
        assertEquals(UnitSystem.METRIC, UnitSystem.ofRegion(listOf("en")))
        assertEquals(UnitSystem.METRIC, UnitSystem.ofRegion(emptyList()))
    }
}
