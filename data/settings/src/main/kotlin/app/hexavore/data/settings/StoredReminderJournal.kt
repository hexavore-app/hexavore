package app.hexavore.data.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderJournal
import app.hexavore.domain.reminder.ReminderLine
import app.hexavore.domain.reminder.ReminderPost
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * Les rappels qui ont sonné, en une clé : une ligne `NOM|millisecondes|0 ou 1|PHRASE` par
 * rappel. Un rappel inconnu (retiré d'une version) se lit comme absent, une phrase inconnue
 * comme aucune. Effacé avec le fichier des rappels.
 */
internal class StoredReminderJournal(
    private val preferences: SharedPreferences,
    private val dispatchers: DispatcherProvider,
) : ReminderJournal {
    override suspend fun posts(): List<ReminderPost> = withContext(dispatchers.io) { read() }

    override suspend fun posted(reminder: Reminder, at: Instant, line: ReminderLine?) = withContext(dispatchers.io) {
        val all = read() + ReminderPost(reminder, at, line = line)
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
        .mapNotNull(::parse)
        .sortedBy { it.at }
        .toList()

    private fun parse(line: String): ReminderPost? {
        val parts = line.split(SEPARATOR)
        val reminder = Reminder.entries.firstOrNull { it.name == parts.getOrNull(NAME) }
        val millis = parts.getOrNull(AT)?.toLongOrNull()
        return if (reminder == null || millis == null) {
            null
        } else {
            ReminderPost(
                reminder = reminder,
                at = Instant.ofEpochMilli(millis),
                opened = parts.getOrNull(OPENED) == YES,
                line = ReminderLine.entries.firstOrNull { it.name == parts.getOrNull(LINE) },
            )
        }
    }

    private fun write(posts: List<ReminderPost>) = preferences.edit {
        putString(
            KEY,
            posts.joinToString("\n") { post ->
                listOf(
                    post.reminder.name,
                    post.at.toEpochMilli(),
                    if (post.opened) YES else NO,
                    post.line?.name.orEmpty(),
                )
                    .joinToString(SEPARATOR)
            },
        )
    }

    private companion object {
        const val KEY = "reminder.journal"
        const val SEPARATOR = "|"
        const val YES = "1"
        const val NO = "0"
        const val NAME = 0
        const val AT = 1
        const val OPENED = 2
        const val LINE = 3
    }
}
