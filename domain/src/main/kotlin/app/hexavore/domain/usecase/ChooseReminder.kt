package app.hexavore.domain.usecase

import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderScheduler
import app.hexavore.domain.reminder.ReminderSettings
import app.hexavore.domain.reminder.ReminderSetup
import kotlinx.coroutines.flow.Flow
import java.time.LocalTime

/** Ce que l'utilisateur a réglé, pour l'écran qui le montre. */
class ObserveReminders(private val settings: ReminderSettings) {
    operator fun invoke(): Flow<ReminderSetup> = settings.observe()
}

/**
 * Change un rappel **et le replanifie**, en un geste : sinon il sonnerait à l'ancienne
 * heure. Tout est replanifié, ce qui ne coûte rien.
 */
class ChooseReminder(private val settings: ReminderSettings, private val scheduler: ReminderScheduler) {
    suspend fun setEnabled(reminder: Reminder, enabled: Boolean) {
        settings.setEnabled(reminder, enabled)
        scheduler.reschedule(settings.current())
    }

    suspend fun setTime(reminder: Reminder, time: LocalTime) {
        settings.setTime(reminder, time)
        scheduler.reschedule(settings.current())
    }
}
