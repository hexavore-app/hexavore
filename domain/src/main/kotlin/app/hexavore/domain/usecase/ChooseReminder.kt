package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderPlan
import app.hexavore.domain.reminder.ReminderScheduler
import app.hexavore.domain.reminder.ReminderSettings
import app.hexavore.domain.reminder.UsualHours
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.time.LocalTime

/** Les heures en vigueur : les réglages, plus ce que le journal apprend. */
class PlanReminders(
    private val settings: ReminderSettings,
    private val diary: DiaryRepository,
    private val clock: Clock,
) {
    fun observe(): Flow<ReminderPlan> {
        val today = clock.today()
        return combine(
            settings.observe(),
            diary.observeRange(today.minusDays(UsualHours.WINDOW_DAYS), today.minusDays(1)),
        ) { setup, dishes -> ReminderPlan(setup, UsualHours.learn(dishes, clock.zone(), today)) }
    }

    suspend fun current(): ReminderPlan = observe().first()
}

/**
 * Replace tous les rappels. Appelé au lancement, à chaque rappel qui sonne (les heures
 * apprises suivent ainsi le journal) et à chaque réglage. Ne coûte rien.
 */
class RescheduleReminders(private val plans: PlanReminders, private val scheduler: ReminderScheduler) {
    suspend operator fun invoke() = scheduler.reschedule(plans.current().schedule)
}

/** Ce que l'utilisateur a réglé, et les heures apprises, pour l'écran qui le montre. */
class ObserveReminders(private val plans: PlanReminders) {
    operator fun invoke(): Flow<ReminderPlan> = plans.observe()
}

/**
 * Change un rappel **et le replanifie**, en un geste : sinon il sonnerait à l'ancienne
 * heure.
 */
class ChooseReminder(private val settings: ReminderSettings, private val reschedule: RescheduleReminders) {
    suspend fun setEnabled(reminder: Reminder, enabled: Boolean) {
        settings.setEnabled(reminder, enabled)
        reschedule()
    }

    suspend fun setTime(reminder: Reminder, time: LocalTime) {
        settings.setTime(reminder, time)
        reschedule()
    }
}
