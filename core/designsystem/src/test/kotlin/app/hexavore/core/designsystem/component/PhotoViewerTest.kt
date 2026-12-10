package app.hexavore.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PhotoViewerTest {
    private val ecran = IntSize(width = 1000, height = 2000)

    @Test
    fun `a taille normale l image ne se deplace pas`() {
        assertEquals(Offset.Zero, boundedOffset(Offset(300f, -400f), ecran, scale = 1f))
    }

    @Test
    fun `grossie, elle se deplace jusqu au bord et pas au dela`() {
        // A 2x, l'image deborde d'une demi-largeur de chaque cote.
        assertEquals(Offset(200f, -400f), boundedOffset(Offset(200f, -400f), ecran, scale = 2f))
        assertEquals(Offset(500f, -1000f), boundedOffset(Offset(900f, -5000f), ecran, scale = 2f))
        assertEquals(Offset(-500f, 1000f), boundedOffset(Offset(-900f, 5000f), ecran, scale = 2f))
    }

    @Test
    fun `un petit glisse lent ne ferme pas`() {
        assertFalse(dismisses(dragged = 100f, height = 2000, velocity = 300f))
    }

    @Test
    fun `un glisse au dela du quart ferme, dans les deux sens`() {
        assertTrue(dismisses(dragged = 600f, height = 2000, velocity = 0f))
        assertTrue(dismisses(dragged = -600f, height = 2000, velocity = 0f))
    }

    @Test
    fun `un geste franc ferme meme court`() {
        assertTrue(dismisses(dragged = 50f, height = 2000, velocity = 3000f))
        assertTrue(dismisses(dragged = -50f, height = 2000, velocity = -3000f))
    }
}
