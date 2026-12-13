package app.hexavore.domain.profile

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Le socle du travail, et la place de « pas de métier » entre le bureau et le métier debout. */
class WorkActivityTest {
    @Test
    fun `sans metier, le socle est entre le bureau et le metier debout`() {
        assertTrue(WorkActivity.AT_HOME.factor > WorkActivity.DESK.factor)
        assertTrue(WorkActivity.AT_HOME.factor < WorkActivity.ON_FEET.factor)
    }

    @Test
    fun `les seances s ajoutent au socle sans metier comme aux autres`() {
        val sansSport = Activity(WorkActivity.AT_HOME).factor
        val troisSeances = Activity(WorkActivity.AT_HOME, WeeklySessions(3)).factor

        assertEquals(0.15, troisSeances - sansSport, 1e-9)
    }
}
