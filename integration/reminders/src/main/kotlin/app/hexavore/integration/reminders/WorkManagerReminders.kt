package app.hexavore.integration.reminders

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderScheduler
import app.hexavore.domain.time.Clock
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Les rappels, planifiés par `WorkManager`. Pas d'alarme exacte : `SCHEDULE_EXACT_ALARM`
 * est réservée aux réveils et agendas. Un travail unique par rappel en `REPLACE` :
 * [reschedule] s'appelle à volonté. Ce qui est éteint s'annule.
 */
@Singleton
class WorkManagerReminders @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock,
) : ReminderScheduler {
    override suspend fun reschedule(schedule: Map<Reminder, LocalTime>) {
        val work = WorkManager.getInstance(context)
        val now = clock.now().atZone(clock.zone())

        Reminder.entries.forEach { reminder ->
            val time = schedule[reminder]
            if (time == null) {
                work.cancelUniqueWork(reminder.workName())
                return@forEach
            }

            val delay = delayUntil(target = time, from = now, zone = clock.zone())
            work.enqueueUniqueWork(
                reminder.workName(),
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<ReminderWorker>()
                    .setInitialDelay(delay.toMinutes(), TimeUnit.MINUTES)
                    .setInputData(Data.Builder().putString(ReminderWorker.KEY_REMINDER, reminder.name).build())
                    .build(),
            )
        }
    }
}

/** Le nom du travail, dérivé de l'énumération. */
private fun Reminder.workName(): String = "rappel." + name.lowercase()
