package app.hexavore.domain.usecase

import app.hexavore.core.testing.InMemoryAppearanceSettings
import app.hexavore.domain.progress.GrowthKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Ce qui pousse, lu par une seule porte. */
class ObserveGrowthKindTest {
    @Test
    fun `sans rien de choisi, la plante`() = runTest {
        assertEquals(GrowthKind.PLANT, ObserveGrowthKind(InMemoryAppearanceSettings())().first())
    }

    @Test
    fun `le magasin dit lequel`() = runTest {
        val magasin = InMemoryAppearanceSettings().apply { setGrowthKind(GrowthKind.CRYSTAL) }

        assertEquals(GrowthKind.CRYSTAL, ObserveGrowthKind(magasin)().first())
    }

    @Test
    fun `un magasin illisible rend la plante`() = runTest {
        val abime = InMemoryAppearanceSettings(failure = true).apply { setGrowthKind(GrowthKind.CRYSTAL) }

        assertEquals(GrowthKind.PLANT, ObserveGrowthKind(abime)().first())
    }
}
