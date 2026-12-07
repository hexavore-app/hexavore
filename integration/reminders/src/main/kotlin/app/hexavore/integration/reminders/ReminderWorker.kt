package app.hexavore.integration.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderScheduler
import app.hexavore.domain.reminder.ReminderSettings
import app.hexavore.domain.usecase.ShouldRemind
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Un rappel. Un travail unique qui replanifie le suivant ([delayUntil]) : un travail
 * périodique glisserait. Il replanifie d'abord, toujours. [ShouldRemind] décide s'il sonne.
 * Sans permission, il s'abstient : elle se demande à l'écran.
 */
@HiltWorker
internal class ReminderWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted parameters: WorkerParameters,
    private val shouldRemind: ShouldRemind,
    private val settings: ReminderSettings,
    private val scheduler: ReminderScheduler,
    private val look: NotificationLook,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val reminder = inputData.getString(KEY_REMINDER)
            ?.let { name -> Reminder.entries.firstOrNull { it.name == name } }
            ?: return Result.success()

        // D'abord replanifier.
        scheduler.reschedule(settings.current())

        if (shouldRemind(reminder)) notify(reminder)
        return Result.success()
    }

    private fun notify(reminder: Reminder) {
        if (!allowed()) return

        ensureChannel()
        val corps = context.getString(reminder.body())
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            // L'icone de l'application.
            .setSmallIcon(look.icon)
            // La teinte de l'icone et du nom.
            .setColor(ContextCompat.getColor(context, look.color))
            .setContentTitle(context.getString(reminder.title()))
            .setContentText(corps)
            // Deplie, le texte reste entier.
            .setStyle(NotificationCompat.BigTextStyle().bigText(corps))
            // Un rappel, pour le systeme.
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            // Elle ouvre l'application.
            .setContentIntent(openApp())
            // Disparait au toucher.
            .setAutoCancel(true)
            .build()

        // Reverifiee ici : Lint ne suit pas l'appel indirect, et une permission retiree
        // entre-temps leve une `SecurityException`.
        runCatching {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                NotificationManagerCompat.from(context).notify(reminder.ordinal, notification)
            }
        }
    }

    /**
     * L'intention du lanceur (ce module ne connaît pas `MainActivity`). `FLAG_IMMUTABLE`,
     * exigé depuis Android 12.
     */
    private fun openApp(): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        return PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE)
    }

    /** La permission, seulement à partir d'Android 13. */
    private fun allowed(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

    /** Un seul canal : les réglages de l'application coupent déjà chaque rappel. */
    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        // Deja cree, ou pas de gestionnaire : rien a faire.
        val manager = context.getSystemService(NotificationManager::class.java)
            ?.takeIf { it.getNotificationChannel(CHANNEL_ID) == null }
            ?: return

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminder_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = context.getString(R.string.reminder_channel_description) },
        )
    }

    internal companion object {
        const val KEY_REMINDER = "rappel"

        const val CHANNEL_ID = "hexavore.reminders"
    }
}

@StringRes
private fun Reminder.title(): Int = when (this) {
    Reminder.BREAKFAST -> R.string.reminder_breakfast_title
    Reminder.LUNCH -> R.string.reminder_lunch_title
    Reminder.DINNER -> R.string.reminder_dinner_title
    Reminder.STREAK -> R.string.reminder_streak_title
}

@StringRes
private fun Reminder.body(): Int = when (this) {
    Reminder.BREAKFAST -> R.string.reminder_breakfast_body
    Reminder.LUNCH -> R.string.reminder_lunch_body
    Reminder.DINNER -> R.string.reminder_dinner_body
    Reminder.STREAK -> R.string.reminder_streak_body
}
