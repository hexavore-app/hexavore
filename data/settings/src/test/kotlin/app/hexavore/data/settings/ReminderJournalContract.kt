package app.hexavore.data.settings

import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderJournal
import app.hexavore.domain.reminder.ReminderPost
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/** Ce que les deux journaux des rappels doivent tenir. */
abstract class ReminderJournalContract {
    /** Le journal sous test, vide. */
    protected abstract fun journal(): ReminderJournal

    @Test
    fun `les rappels se relisent du plus ancien au plus recent`() = runBlocking {
        val journal = journal()
        journal.posted(Reminder.LUNCH, AT.plusSeconds(60))
        journal.posted(Reminder.BREAKFAST, AT)

        assertEquals(
            listOf(ReminderPost(Reminder.BREAKFAST, AT), ReminderPost(Reminder.LUNCH, AT.plusSeconds(60))),
            journal.posts(),
        )
    }

    @Test
    fun `seul le dernier rappel touche est marque`() = runBlocking {
        val journal = journal()
        journal.posted(Reminder.LUNCH, AT)
        journal.posted(Reminder.LUNCH, AT.plusSeconds(60))
        journal.posted(Reminder.DINNER, AT.plusSeconds(120))

        journal.opened(Reminder.LUNCH)
        journal.opened(Reminder.STREAK)

        assertEquals(listOf(false, true, false), journal.posts().map { it.opened })
    }

    @Test
    fun `chaque rappel garde ses derniers, sans toucher aux autres`() = runBlocking {
        val journal = journal()
        journal.posted(Reminder.DINNER, AT)
        repeat(ReminderJournal.KEPT + 2) { journal.posted(Reminder.LUNCH, AT.plusSeconds(it + 1L)) }

        val lunches = journal.posts().filter { it.reminder == Reminder.LUNCH }
        assertEquals(ReminderJournal.KEPT, lunches.size)
        assertEquals(AT.plusSeconds(3), lunches.first().at)
        assertEquals(1, journal.posts().count { it.reminder == Reminder.DINNER })
    }

    private companion object {
        val AT: Instant = Instant.parse("2026-03-15T11:00:00Z")
    }
}
