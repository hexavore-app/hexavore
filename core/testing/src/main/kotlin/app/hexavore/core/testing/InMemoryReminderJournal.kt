package app.hexavore.core.testing

import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderJournal
import app.hexavore.domain.reminder.ReminderLine
import app.hexavore.domain.reminder.ReminderPost
import java.time.Instant

/** Les rappels qui ont sonné, en mémoire, gardés comme dans le vrai. */
class InMemoryReminderJournal(initial: List<ReminderPost> = emptyList()) : ReminderJournal {
    private val posts = initial.toMutableList()

    override suspend fun posts(): List<ReminderPost> = posts.sortedBy { it.at }

    override suspend fun posted(reminder: Reminder, at: Instant, line: ReminderLine?) {
        posts += ReminderPost(reminder, at, line = line)
        val own = posts.filter { it.reminder == reminder }.sortedBy { it.at }
        posts.removeAll(own.dropLast(ReminderJournal.KEPT).toSet())
    }

    override suspend fun opened(reminder: Reminder) {
        val last = posts.filter { it.reminder == reminder }.maxByOrNull { it.at } ?: return
        posts[posts.indexOf(last)] = last.copy(opened = true)
    }
}
