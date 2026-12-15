package app.hexavore.core.designsystem.component

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Le trait d'or fait le tour une fois puis s'efface ; la lueur d'un quartier monte et retombe. */
class HexagonMomentsTest {
    @Test
    fun `le trait d or part de rien, fait le tour, puis s efface`() {
        assertEquals(TracePose(0f, 0f), PerfectTrace.pose(0f))
        assertEquals(TracePose(1f, 1f), PerfectTrace.pose(0.6f))
        assertEquals(0f, PerfectTrace.pose(1f).alpha, 1e-6f)
    }

    @Test
    fun `le trait avance sans jamais reculer`() {
        val poses = (0..100).map { PerfectTrace.pose(it / 100f).drawn }
        assertTrue(poses.zipWithNext().all { (a, b) -> b >= a })
    }

    @Test
    fun `la lueur d un quartier monte puis retombe a rien`() {
        assertEquals(0f, quarterFlash(0f))
        assertEquals(1f, quarterFlash(0.5f), 1e-6f)
        assertEquals(0f, quarterFlash(1f), 1e-6f)
    }
}
