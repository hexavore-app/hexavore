package app.hexavore.data.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderJournal
import app.hexavore.domain.reminder.ReminderPost
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * Les rappels qui ont sonné, en une clé : une ligne `NOM|millisecondes|0 ou 1` par rappel.
 * Un nom inconnu (un rappel retiré d'une version) se lit comme absent. Effacé avec le
 * fichier des rappels.
 */
internal class StoredReminderJournal(
    private val preferences: SharedPreferences,
    private val dispatchers: DispatcherProvider,
) : ReminderJournal {
    override suspend fun posts(): List<ReminderPost> = withContext(dispatchers.io) { read() }

    override suspend fun posted(reminder: Reminder, at: Instant) = withContext(dispatchers.io) {
        val all = read() + ReminderPost(reminder, at)
        val own = all.filter { it.reminder == reminder }
        write(all - own.dropLast(ReminderJournal.KEPT).toSet())
    }

    override suspend fun opened(reminder: Reminder) = withContext(dispatchers.io) {
        val all = read()
        val last = all.lastOrNull { it.reminder == reminder } ?: return@withContext
        write(all.map { if (it == last) it.copy(opened = true) else it })
    }

    private fun read(): List<ReminderPost> = preferences.getString(KEY, null).orEmpty()
        .lineSequence()
        .mapNotNull { line ->
            val parts = line.split(SEPARATOR)
            val reminder = Reminder.entries.firstOrNull { it.name == parts.getOrNull(0) }
            val millis = parts.getOrNull(1)?.toLongOrNull()
            if (reminder == null ||
                millis == null
            ) {
                null
            } else {
                ReminderPost(
                    reminder,
                    Instant.ofEpochMilli(millis),
                    parts.getOrNull(2) == OPENED,
                )
            }
        }
        .sortedBy { it.at }
        .toList()

    private fun write(posts: List<ReminderPost>) = preferences.edit {
        putString(
            KEY,
            posts.joinToString("\n") {
                listOf(it.reminder.name, it.at.toEpochMilli(), if (it.opened) OPENED else "0").joinToString(SEPARATOR)
            },
        )
    }

    private companion object {
        const val KEY = "reminder.journal"
        const val SEPARATOR = "|"
        const val OPENED = "1"
    }
}
