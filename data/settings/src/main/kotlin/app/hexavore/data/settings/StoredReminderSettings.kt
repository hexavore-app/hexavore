package app.hexavore.data.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderSettings
import app.hexavore.domain.reminder.ReminderSetup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.time.LocalTime

/**
 * Les rappels et leur heure, deux clés par rappel. Absent vaut allumé, à l'heure par défaut
 * (qui n'est écrite que si on la déplace). L'heure est en minutes depuis minuit.
 */
internal class StoredReminderSettings(
    private val preferences: SharedPreferences,
    private val dispatchers: DispatcherProvider,
) : ReminderSettings {
    private val setup = MutableStateFlow(preferences.readSetup())

    override fun observe(): Flow<ReminderSetup> = setup

    override suspend fun current(): ReminderSetup = setup.value

    override suspend fun setEnabled(reminder: Reminder, enabled: Boolean) = withContext(dispatchers.io) {
        preferences.edit { putBoolean(reminder.key(), enabled) }
        reread()
    }

    override suspend fun setTime(reminder: Reminder, time: LocalTime) = withContext(dispatchers.io) {
        preferences.edit { putInt(reminder.timeKey(), time.hour * MINUTES_PER_HOUR + time.minute) }
        reread()
    }

    override suspend fun permissionAsked(): Boolean = withContext(dispatchers.io) {
        preferences.getBoolean(PERMISSION_ASKED, false)
    }

    override suspend fun markPermissionAsked() = withContext(dispatchers.io) {
        preferences.edit { putBoolean(PERMISSION_ASKED, true) }
    }

    /** Oublie les réglages des rappels et ce qui a déjà été annoncé. Appelé par l'effacement. */
    internal suspend fun forget() = withContext(dispatchers.io) {
        preferences.edit {
            Reminder.entries.forEach {
                remove(it.key())
                remove(it.timeKey())
            }
            // Une application effacee redemande la permission, et repart d'une base neuve.
            remove(PERMISSION_ASKED)
            remove(ANNOUNCED_STAGE)
            remove(ANNOUNCED_ADJUSTMENT)
        }
        reread()
    }

    /** Relire le disque plutôt que modifier la mémoire. */
    private fun reread() {
        setup.value = preferences.readSetup()
    }
}

private fun Reminder.key(): String = "reminder." + name.lowercase()

private fun Reminder.timeKey(): String = key() + ".time"

private fun SharedPreferences.readSetup(): ReminderSetup = ReminderSetup(
    enabled = Reminder.entries.filterTo(mutableSetOf()) { getBoolean(it.key(), it.onByDefault) },
    times = Reminder.entries.mapNotNull { reminder ->
        val minutes = getInt(reminder.timeKey(), UNSET)
        if (minutes == UNSET) {
            null
        } else {
            reminder to LocalTime.of(minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
        }
    }.toMap(),
)

private const val PERMISSION_ASKED = "reminder.permission_asked"

/** Personne n'a déplacé ce rappel : son défaut s'applique. */
private const val UNSET = -1

private const val MINUTES_PER_HOUR = 60
