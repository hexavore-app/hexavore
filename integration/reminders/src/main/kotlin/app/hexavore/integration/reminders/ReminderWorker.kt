package app.hexavore.integration.reminders

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.Ring
import app.hexavore.domain.usecase.ComposeReminder
import app.hexavore.domain.usecase.ProgressReminders
import app.hexavore.domain.usecase.RescheduleReminders
import app.hexavore.domain.usecase.ShouldRemind
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Un rappel. Un travail unique qui replanifie le suivant ([delayUntil]) : un travail
 * périodique glisserait. Il replanifie d'abord, toujours. [ShouldRemind] décide s'il sonne ;
 * [ReminderPoster] le pose et le consigne au journal. Sans permission, il s'abstient : elle se
 * demande à l'écran.
 */
@HiltWorker
internal class ReminderWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val shouldRemind: ShouldRemind,
    private val compose: ComposeReminder,
    private val reschedule: RescheduleReminders,
    private val poster: ReminderPoster,
    private val progress: ProgressReminders,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val reminder = inputData.getString(KEY_REMINDER)
            ?.let { name -> Reminder.entries.firstOrNull { it.name == name } }
            ?: return Result.success()

        // D'abord replanifier : les heures apprises suivent le journal.
        reschedule()

        val ring = shouldRemind(reminder)
        if (ring != Ring.SILENT) {
            poster.post(compose(reminder, ring))
            progress.announced(reminder)
        }
        return Result.success()
    }

    internal companion object {
        const val KEY_REMINDER = "rappel"
    }
}
