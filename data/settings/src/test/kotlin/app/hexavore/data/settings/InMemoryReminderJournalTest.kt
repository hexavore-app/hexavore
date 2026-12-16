package app.hexavore.data.settings

import app.hexavore.core.testing.InMemoryReminderJournal
import app.hexavore.domain.reminder.ReminderJournal

/** Le contrat joué sur le faux, à côté de [StoredReminderJournalTest]. */
class InMemoryReminderJournalTest : ReminderJournalContract() {
    override fun journal(): ReminderJournal = InMemoryReminderJournal()
}
