package app.hexavore.domain.usecase

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryReminderSettings
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Régler un rappel le replanifie aussitôt, aux heures en vigueur. */
class ChooseReminderTest {
    private val settings = InMemoryReminderSettings()
    private val diary = InMemoryDiaryRepository()
    private val clock = FixedClock.atNoon(TODAY)
    private val plans = PlanReminders(settings, diary, clock)
    private val scheduler = RecordingScheduler()
    private val choose = ChooseReminder(settings, RescheduleReminders(plans, scheduler))

    @Test
    fun `eteindre un rappel le retire de ce qui est planifie`() = runTest {
        choose.setEnabled(Reminder.LUNCH, enabled = false)

        assertFalse(Reminder.LUNCH in scheduler.calls.single())
        assertTrue(Reminder.DINNER in scheduler.calls.single())
    }

    @Test
    fun `deplacer un rappel replanifie a la nouvelle heure`() = runTest {
        val sept = LocalTime.of(7, 0)

        choose.setTime(Reminder.BREAKFAST, sept)

        assertEquals(sept, scheduler.calls.single()[Reminder.BREAKFAST])
    }

    @Test
    fun `une heure apprise remplace le defaut, pas une heure reglee a la main`() = runTest {
        // Un dejeuner note a 13 h depuis deux semaines : le rappel passe a 13 h 45.
        diary.setContent((1L..14L).map { lunch(TODAY.minusDays(it), LocalTime.of(13, 0)) })

        val plan = ObserveReminders(plans)().first()
        assertEquals(LocalTime.of(13, 45), plan[Reminder.LUNCH])
        assertTrue(plan.isLearned(Reminder.LUNCH))
        assertEquals(Reminder.DINNER.default, plan[Reminder.DINNER])

        choose.setTime(Reminder.LUNCH, LocalTime.of(12, 0))
        assertEquals(LocalTime.of(12, 0), scheduler.calls.single()[Reminder.LUNCH])
        assertFalse(plans.current().isLearned(Reminder.LUNCH))
    }

    private fun lunch(date: LocalDate, at: LocalTime) = Dish(
        id = DishId(date.toString()),
        date = date,
        source = EntrySource.MANUAL,
        loggedAt = date.atTime(at).atZone(ZoneId.of("Europe/Paris")).toInstant(),
        entries = emptyList(),
    )

    private class RecordingScheduler : ReminderScheduler {
        val calls = mutableListOf<Map<Reminder, LocalTime>>()

        override suspend fun reschedule(schedule: Map<Reminder, LocalTime>) {
            calls += schedule
        }
    }

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 3, 15)
    }
}
