package app.hexavore.feature.scan

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** L'éclair d'un code lu, et la zone où viser. */
class ScanMarksTest {
    @Test
    fun `l eclair part fort et s eteint, la coche est tracee a mi-temps`() {
        assertEquals(FlashPose(flash = 1f, check = 0f), ScanFlash.pose(0f))
        assertEquals(1f, ScanFlash.pose(0.5f).check)
        assertEquals(0f, ScanFlash.pose(1f).flash)
    }

    @Test
    fun `la zone de visee est centree et tient dans l image`() {
        val zone = ScanZone.of(1080f, 2400f)

        assertEquals(1080f, zone.left * 2 + zone.width, 1e-3f)
        assertEquals(2400f, zone.top * 2 + zone.height, 1e-3f)
        assertTrue(zone.height < zone.width)
    }
}
