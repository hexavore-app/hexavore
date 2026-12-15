package app.hexavore.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** La photo part de sa vignette et finit en plein écran. */
class PhotoOpeningTest {
    private val ecran = Size(1000f, 2000f)
    private val vignette = Rect(left = 100f, top = 300f, right = 200f, bottom = 400f)

    @Test
    fun `au depart, la photo couvre la vignette, centree sur elle`() {
        val pose = PhotoPose.at(0f, vignette, ecran)

        assertEquals(0.1f, pose.scale, 1e-6f)
        assertEquals(Offset(150f - 500f, 350f - 1000f), pose.shift)
    }

    @Test
    fun `a la fin, la photo est en plein ecran`() {
        assertEquals(PhotoPose(1f, Offset.Zero), PhotoPose.at(1f, vignette, ecran))
    }
}
