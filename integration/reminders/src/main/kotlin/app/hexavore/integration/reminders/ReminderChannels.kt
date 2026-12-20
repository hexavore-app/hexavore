package app.hexavore.integration.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderChannel

/**
 * Un canal Android par [ReminderChannel], que les réglages du téléphone coupent un à un.
 * L'ancien canal unique est retiré, sinon il resterait listé vide.
 */
internal object ReminderChannels {
    private const val LEGACY = "hexavore.reminders"

    fun of(reminder: Reminder): String = id(reminder.channel)

    fun id(channel: ReminderChannel): String = "hexavore." + channel.name.lowercase()

    fun ensure(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        manager.deleteNotificationChannel(LEGACY)
        ReminderChannel.entries
            .filter { manager.getNotificationChannel(id(it)) == null }
            .forEach { channel ->
                val (name, description) = texts(channel)
                manager.createNotificationChannel(
                    NotificationChannel(id(channel), context.getString(name), NotificationManager.IMPORTANCE_DEFAULT)
                        .apply { this.description = context.getString(description) },
                )
            }
    }

    private fun texts(channel: ReminderChannel): Pair<Int, Int> = when (channel) {
        ReminderChannel.STREAK -> R.string.reminder_channel_streak to R.string.reminder_channel_streak_description
        ReminderChannel.MEALS -> R.string.reminder_channel_meals to R.string.reminder_channel_meals_description
        ReminderChannel.WEIGHT -> R.string.reminder_channel_weight to R.string.reminder_channel_weight_description
        ReminderChannel.PROGRESS -> R.string.reminder_channel_progress to R.string.reminder_channel_progress_description
    }
}
