package app.hexavore.data.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.reminder.ReminderAnnouncements
import kotlinx.coroutines.withContext

/** Ce qui a été annoncé, dans le fichier des rappels. Effacé avec eux (voir [StoredReminderSettings.forget]). */
internal class StoredReminderAnnouncements(
    private val preferences: SharedPreferences,
    private val dispatchers: DispatcherProvider,
) : ReminderAnnouncements {
    override suspend fun announcedStage(): Int? = withContext(dispatchers.io) {
        preferences.optionalInt(ANNOUNCED_STAGE)
    }

    override suspend fun announceStage(stage: Int) = withContext(dispatchers.io) {
        preferences.edit { putInt(ANNOUNCED_STAGE, stage) }
    }

    override suspend fun announcedAdjustment(): Int? = withContext(dispatchers.io) {
        preferences.optionalInt(ANNOUNCED_ADJUSTMENT)
    }

    override suspend fun announceAdjustment(kcal: Int) = withContext(dispatchers.io) {
        preferences.edit { putInt(ANNOUNCED_ADJUSTMENT, kcal) }
    }
}

/** Partagées avec l'effacement des réglages, qui les oublie avec le reste. */
internal const val ANNOUNCED_STAGE = "reminder.announced.stage"
internal const val ANNOUNCED_ADJUSTMENT = "reminder.announced.adjustment"

/** Une valeur absente reste `null` : `0` est une vraie étape, et `0` kcal une vraie suggestion. */
private fun SharedPreferences.optionalInt(key: String): Int? = if (contains(key)) getInt(key, 0) else null
