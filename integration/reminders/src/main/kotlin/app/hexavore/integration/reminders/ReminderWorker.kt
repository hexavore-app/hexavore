package app.hexavore.integration.reminders

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderJournal
import app.hexavore.domain.reminder.Ring
import app.hexavore.domain.time.Clock
import app.hexavore.domain.usecase.RescheduleReminders
import app.hexavore.domain.usecase.ShouldRemind
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Un rappel. Un travail unique qui replanifie le suivant ([delayUntil]) : un travail
 * périodique glisserait. Il replanifie d'abord, toujours. [ShouldRemind] décide s'il sonne ;
 * ce qui a sonné s'écrit au [ReminderJournal]. Sans permission, il s'abstient : elle se
 * demande à l'écran.
 */
@HiltWorker
internal class ReminderWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted parameters: WorkerParameters,
    private val shouldRemind: ShouldRemind,
    private val reschedule: RescheduleReminders,
    private val journal: ReminderJournal,
    private val clock: Clock,
    private val look: NotificationLook,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val reminder = inputData.getString(KEY_REMINDER)
            ?.let { name -> Reminder.entries.firstOrNull { it.name == name } }
            ?: return Result.success()

        // D'abord replanifier : les heures apprises suivent le journal.
        reschedule()

        val ring = shouldRemind(reminder)
        if (ring != Ring.SILENT && notify(reminder, ring)) journal.posted(reminder, clock.now())
        return Result.success()
    }

    /** `true` si la notification est partie. */
    private fun notify(reminder: Reminder, ring: Ring): Boolean {
        if (!allowed()) return false

        ReminderChannels.ensure(context)
        val title = context.getString(ReminderTexts.title(reminder, ring))
        val body = context.getString(ReminderTexts.body(reminder, ring))
        val notification = NotificationCompat.Builder(context, ReminderChannels.of(reminder))
            // L'icone de l'application.
            .setSmallIcon(look.icon)
            // La teinte de l'icone et du nom.
            .setColor(ContextCompat.getColor(context, look.color))
            .setContentTitle(title)
            .setContentText(body)
            // Deplie, le texte reste entier.
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            // Un rappel, pour le systeme.
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            // Elle ouvre l'application, en disant quel rappel a ete touche.
            .setContentIntent(ReminderIntents.open(context, reminder))
            // Disparait au toucher.
            .setAutoCancel(true)
            .build()

        // Reverifiee ici : Lint ne suit pas l'appel indirect, et une permission retiree
        // entre-temps leve une `SecurityException`.
        return runCatching {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (granted) NotificationManagerCompat.from(context).notify(reminder.ordinal, notification)
            granted
        }.getOrDefault(false)
    }

    /** La permission, seulement à partir d'Android 13. */
    private fun allowed(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

    internal companion object {
        const val KEY_REMINDER = "rappel"
    }
}
