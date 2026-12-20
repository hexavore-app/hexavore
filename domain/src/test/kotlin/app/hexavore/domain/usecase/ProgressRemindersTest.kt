package app.hexavore.domain.usecase

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryAdjustmentSettings
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.core.testing.InMemoryProfiles
import app.hexavore.core.testing.InMemoryProgressStore
import app.hexavore.core.testing.InMemoryReminderAnnouncements
import app.hexavore.core.testing.InMemoryWeightLog
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntryId
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.FoodEntry
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.GoalId
import app.hexavore.domain.goal.GoalOrigin
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.nutrition.Macros
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderPost
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class ProgressRemindersTest {
    private val diary = InMemoryDiaryRepository()
    private val announcements = InMemoryReminderAnnouncements()
    private val clock = FixedClock.atNoon(TODAY)
    private val observeProgress = ObserveProgress(diary, InMemoryGoals(listOf(GOAL)), InMemoryProgressStore(), clock)
    private val suggestions = SuggestGoalAdjustment(
        InMemoryWeightLog(),
        diary,
        InMemoryGoals(listOf(GOAL)),
        InMemoryProfiles(),
        InMemoryAdjustmentSettings(),
        clock,
    )
    private val reminders = ProgressReminders(observeProgress, suggestions, diary, announcements, clock)

    @Test
    fun `une etape ne s'annonce pas tant que la base n'est pas posee`() = runTest {
        diary.setContent(loggedEveryDay(TODAY.minusDays(60), TODAY.minusDays(1)))
        assertTrue(stage() >= 1, "precondition : au moins une etape franchie")

        assertFalse(reminders.hasSomethingToSay(Reminder.STAGE, emptyList(), TODAY))
    }

    @Test
    fun `la base pose a l'etape actuelle, sans annonce, puis la suivante sonne`() = runTest {
        diary.setContent(loggedEveryDay(TODAY.minusDays(60), TODAY.minusDays(1)))
        reminders.settleBaseline()
        assertEquals(stage(), announcements.announcedStage())
        assertFalse(reminders.hasSomethingToSay(Reminder.STAGE, emptyList(), TODAY))

        announcements.announceStage(stage() - 1)
        // Une etape franchie depuis la base : c'est le cas de l'annonce.
        assertTrue(reminders.hasSomethingToSay(Reminder.STAGE, emptyList(), TODAY))
    }

    @Test
    fun `une fois l'etape annoncee, elle ne sonne plus`() = runTest {
        diary.setContent(loggedEveryDay(TODAY.minusDays(60), TODAY.minusDays(1)))
        announcements.announceStage(0)

        reminders.announced(Reminder.STAGE)

        assertEquals(stage(), announcements.announcedStage())
        assertFalse(reminders.hasSomethingToSay(Reminder.STAGE, emptyList(), TODAY))
    }

    @Test
    fun `la base ne s'ecrase pas une fois posee`() = runTest {
        diary.setContent(loggedEveryDay(TODAY.minusDays(60), TODAY.minusDays(1)))
        announcements.announceStage(0)

        reminders.settleBaseline()

        assertEquals(0, announcements.announcedStage())
    }

    @Test
    fun `une serie cassee sonne une fois, et se tait apres une annonce depuis la cassure`() = runTest {
        // Un seul repas, il y a deux jours : la serie est cassee, rien n'a repris.
        diary.setContent(listOf(dishOn(TODAY.minusDays(2))))
        assertTrue(reminders.hasSomethingToSay(Reminder.FADING, emptyList(), TODAY), "la cassure sonne")

        val annoncee = ReminderPost(Reminder.FADING, TODAY.minusDays(1).atHour(19))
        assertFalse(
            reminders.hasSomethingToSay(Reminder.FADING, listOf(annoncee), TODAY),
            "deja dite pour cette cassure",
        )
    }

    @Test
    fun `une serie qui n'a jamais commence ne fane pas`() = runTest {
        assertFalse(reminders.hasSomethingToSay(Reminder.FADING, emptyList(), TODAY))
    }

    @Test
    fun `sans suggestion d'ajustement, rien a dire, et rien a noter`() = runTest {
        assertFalse(reminders.hasSomethingToSay(Reminder.ADJUSTMENT, emptyList(), TODAY))

        reminders.announced(Reminder.ADJUSTMENT)

        assertNull(announcements.announcedAdjustment())
    }

    private suspend fun stage(): Int = observeProgress().first().stage

    /** Un repas par jour, du premier au dernier jour donnes, pour que la serie tienne. */
    private fun loggedEveryDay(first: LocalDate, last: LocalDate): List<Dish> =
        generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.map { dishOn(it) }.toList()

    private fun dishOn(date: LocalDate): Dish = Dish(
        id = DishId("plat-$date"),
        date = date,
        source = EntrySource.MANUAL,
        loggedAt = date.atTime(12, 0).toInstant(ZoneOffset.UTC),
        entries = listOf(
            FoodEntry(
                id = EntryId("ligne-$date"),
                dishId = DishId("plat-$date"),
                displayName = "Aliment",
                quantity = 100.0,
                unit = "g",
                grams = 100.0,
                macros = Macros(10.0, 1.0, 200.0, 40.0, 60.0, 30.0),
            ),
        ),
    )

    private fun LocalDate.atHour(hour: Int) = atTime(hour, 0).atZone(PARIS).toInstant()

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 9, 29)
        val PARIS: ZoneId = ZoneId.of("Europe/Paris")

        val GOAL = Goal(
            id = GoalId("objectif"),
            startedAt = TODAY.minusYears(1),
            origin = GoalOrigin.CALCULATED,
            strategy = GoalStrategy.LOSE,
            daily = DailyGoal(kcal = 2000.0, protein = 120.0, carbs = 220.0, sugars = 50.0, fat = 67.0, fiber = 30.0),
        )
    }
}
