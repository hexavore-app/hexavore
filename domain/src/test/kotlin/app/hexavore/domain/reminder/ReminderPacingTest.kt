package app.hexavore.domain.reminder

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Peu, espacés, jamais la nuit, et de moins en moins quand on les ignore. */
class ReminderPacingTest {
    @Test
    fun `un rappel compte comme ignore deux heures apres, sans reponse`() {
        val post = ReminderPost(Reminder.LUNCH, NOW.minusSeconds(HOUR))
        assertEquals(0, ReminderPacing.ignoredRun(listOf(post), emptyList(), NOW), "trop tot pour le dire")

        val older = post.copy(at = NOW.minusSeconds(2 * HOUR))
        assertEquals(1, ReminderPacing.ignoredRun(listOf(older), emptyList(), NOW))
    }

    @Test
    fun `un plat note ou un rappel touche remet le compte a zero`() {
        val posts = (5L downTo 1L).map { ReminderPost(Reminder.LUNCH, NOW.minusSeconds(it * DAY)) }
        assertEquals(5, ReminderPacing.ignoredRun(posts, emptyList(), NOW))

        val answer = NOW.minusSeconds(3 * DAY - HOUR)
        assertEquals(2, ReminderPacing.ignoredRun(posts, listOf(answer), NOW))

        val touched = posts.mapIndexed { index, post -> post.copy(opened = index == 3) }
        assertEquals(1, ReminderPacing.ignoredRun(touched, emptyList(), NOW))
    }

    @Test
    fun `tous les jours, un jour sur deux, la pause, puis rien`() {
        val today = LocalDate.of(2026, 3, 15)
        val yesterday = today.minusDays(1)
        val before = today.minusDays(2)

        assertEquals(Ring.REMIND, ReminderPacing.paced(run = 0, lastPosted = null, today = today))
        assertEquals(Ring.REMIND, ReminderPacing.paced(run = 2, lastPosted = yesterday, today = today))
        assertEquals(Ring.SILENT, ReminderPacing.paced(run = 3, lastPosted = yesterday, today = today))
        assertEquals(Ring.REMIND, ReminderPacing.paced(run = 3, lastPosted = before, today = today))
        assertEquals(Ring.REMIND, ReminderPacing.paced(run = 6, lastPosted = before, today = today))
        assertEquals(Ring.SILENT, ReminderPacing.paced(run = 7, lastPosted = yesterday, today = today))
        assertEquals(Ring.PAUSE, ReminderPacing.paced(run = 7, lastPosted = before, today = today))
        assertEquals(Ring.SILENT, ReminderPacing.paced(run = 8, lastPosted = before, today = today))
    }

    @Test
    fun `la nuit se tait, de 22 h a 8 h, sauf a une heure reglee a la main`() {
        val evening = ZonedDateTime.of(2026, 3, 15, 21, 59, 0, 0, PARIS)
        assertTrue(ReminderPacing.allows(emptyList(), evening, fixed = false))
        assertFalse(ReminderPacing.allows(emptyList(), evening.plusMinutes(1), fixed = false))
        assertFalse(ReminderPacing.allows(emptyList(), evening.plusHours(9).plusMinutes(59), fixed = false))
        assertTrue(ReminderPacing.allows(emptyList(), evening.plusHours(10).plusMinutes(1), fixed = false))
        assertTrue(ReminderPacing.allows(emptyList(), evening.plusMinutes(1), fixed = true))
    }

    @Test
    fun `trois heures d'ecart au moins`() {
        val noon = ZonedDateTime.of(2026, 3, 15, 12, 0, 0, 0, PARIS)
        val threeHoursAgo = ReminderPost(Reminder.BREAKFAST, noon.minusHours(3).toInstant())
        assertTrue(ReminderPacing.allows(listOf(threeHoursAgo), noon, fixed = false))

        val closer = threeHoursAgo.copy(at = noon.minusHours(3).plusMinutes(1).toInstant())
        assertFalse(ReminderPacing.allows(listOf(closer), noon, fixed = false))
    }

    @Test
    fun `trois par jour, la veille ne compte pas`() {
        val evening = ZonedDateTime.of(2026, 3, 15, 20, 0, 0, 0, PARIS)
        val two = listOf(10L, 6L).map { ReminderPost(Reminder.LUNCH, evening.minusHours(it).toInstant()) }
        assertTrue(ReminderPacing.allows(two, evening, fixed = false))

        val three = two + ReminderPost(Reminder.LUNCH, evening.minusHours(11).toInstant())
        assertFalse(ReminderPacing.allows(three, evening, fixed = false))

        val yesterday = three.map { it.copy(at = it.at.minusSeconds(DAY)) }
        assertTrue(ReminderPacing.allows(yesterday, evening, fixed = false))
    }

    private companion object {
        val PARIS: ZoneId = ZoneId.of("Europe/Paris")
        val NOW: Instant = Instant.parse("2026-03-15T11:00:00Z")
        const val HOUR = 3600L
        const val DAY = 24 * HOUR
    }
}
