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
import app.hexavore.domain.reminder.ReminderMessage
import app.hexavore.domain.reminder.Ring
import app.hexavore.domain.time.Clock
import app.hexavore.domain.usecase.ComposeReminder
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
    private val compose: ComposeReminder,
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
        if (ring != Ring.SILENT) {
            val message = compose(reminder, ring)
            if (notify(message)) journal.posted(reminder, clock.now(), message.line)
        }
        return Result.success()
    }

    /** `true` si la notification est partie. */
    private fun notify(message: ReminderMessage): Boolean {
        if (!allowed()) return false

        ReminderChannels.ensure(context)
        val reminder = message.reminder
        val body = ReminderTexts.body(context, message)
        val builder = NotificationCompat.Builder(context, ReminderChannels.of(reminder))
            .styled()
            .setContentTitle(ReminderTexts.title(context, message))
            .setContentText(body)
            // Deplie, le texte reste entier.
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            // Elle ouvre l'application, en disant quel rappel a ete touche.
            .setContentIntent(ReminderIntents.open(context, ReminderTap(reminder, ReminderAction.OPEN)))
        actions(message).forEach { (label, tap) ->
            builder.addAction(0, context.getString(label), ReminderIntents.open(context, tap))
        }

        // Une annonce de pause ne dit rien de personnel ; un rappel, si.
        if (message.line != null) {
            builder.setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(
                    NotificationCompat.Builder(context, ReminderChannels.of(reminder))
                        .styled()
                        .setContentTitle(ReminderTexts.public(context, reminder))
                        .build(),
                )
        }

        // Reverifiee ici : Lint ne suit pas l'appel indirect, et une permission retiree
        // entre-temps leve une `SecurityException`.
        return runCatching {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (granted) NotificationManagerCompat.from(context).notify(reminder.notificationId, builder.build())
            granted
        }.getOrDefault(false)
    }

    /** Ce qui ne change pas d'un rappel à l'autre : l'icône, sa teinte, la catégorie. */
    private fun NotificationCompat.Builder.styled(): NotificationCompat.Builder = setSmallIcon(look.icon)
        .setColor(ContextCompat.getColor(context, look.color))
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        // Disparait au toucher.
        .setAutoCancel(true)

    /** La permission, seulement à partir d'Android 13. */
    private fun allowed(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

    internal companion object {
        const val KEY_REMINDER = "rappel"
    }
}

/**
 * Les boutons : « Noter » toujours, « Photo » avec une clé d'IA, « Comme hier » s'il y a un
 * plat d'hier. Rien sur une pause.
 */
private fun actions(message: ReminderMessage): List<Pair<Int, ReminderTap>> {
    if (message.line == null) return emptyList()
    val reminder = message.reminder
    return buildList {
        add(R.string.reminder_action_note to ReminderTap(reminder, ReminderAction.NOTE))
        if (message.photo) add(R.string.reminder_action_photo to ReminderTap(reminder, ReminderAction.PHOTO))
        message.again?.let { add(R.string.reminder_action_again to ReminderTap(reminder, ReminderAction.AGAIN, it.id)) }
    }
}
