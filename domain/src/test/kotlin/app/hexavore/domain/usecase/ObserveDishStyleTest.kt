package app.hexavore.domain.usecase

import app.hexavore.core.testing.InMemoryAppearanceSettings
import app.hexavore.domain.appearance.DishDisplayStyle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Le style d'affichage des plats, lu par une seule porte. */
class ObserveDishStyleTest {
    @Test
    fun `sans rien de choisi, le simplifie`() = runTest {
        assertEquals(DishDisplayStyle.SIMPLE, ObserveDishStyle(InMemoryAppearanceSettings())().first())
    }

    @Test
    fun `le magasin dit lequel`() = runTest {
        val magasin = InMemoryAppearanceSettings(initialStyle = DishDisplayStyle.DETAILED)

        assertEquals(DishDisplayStyle.DETAILED, ObserveDishStyle(magasin)().first())
    }

    @Test
    fun `un magasin illisible rend le simplifie`() = runTest {
        // Un reglage illisible rend le simplifie.
        val abime = InMemoryAppearanceSettings(initialStyle = DishDisplayStyle.DETAILED, failure = true)

        assertEquals(DishDisplayStyle.SIMPLE, ObserveDishStyle(abime)().first())
    }
}
