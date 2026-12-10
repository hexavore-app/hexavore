package app.hexavore.domain.profile

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** Zero a cinq seances par semaine, bornes comprises. */
internal class WeeklySessionsTest {
    @Test
    fun `zero et cinq sont dans la plage`() {
        assertEquals(0, WeeklySessions.NONE.count)
        assertEquals(WeeklySessions.MAX_SESSIONS, WeeklySessions(WeeklySessions.MAX_SESSIONS).count)
    }

    @Test
    fun `en dessous de zero ou au-dela de cinq, c'est refuse`() {
        assertThrows<IllegalArgumentException> { WeeklySessions(-1) }
        assertThrows<IllegalArgumentException> { WeeklySessions(WeeklySessions.MAX_SESSIONS + 1) }
    }
}
