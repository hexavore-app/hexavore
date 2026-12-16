package app.hexavore.domain.reminder

import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.MealMoment
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** L'heure d'un rappel suit celle où l'on note son repas, une fois l'habitude visible. */
class UsualHoursTest {
    @Test
    fun `la mediane des heures, une par jour, plus 45 minutes`() {
        val times = listOf(12 to 10, 12 to 40, 13 to 0, 12 to 50, 14 to 30, 12 to 55, 12 to 45, 13 to 5)
        val dishes = times.mapIndexed { index, (h, m) -> lunch(daysAgo = index + 1L, at = LocalTime.of(h, m)) } +
            // Un second plat le meme jour ne compte pas : la premiere heure seule.
            lunch(daysAgo = 1, at = LocalTime.of(15, 0), id = "apres")

        assertEquals(LocalTime.of(12, 55), UsualHours.usual(dishes, MealMoment.LUNCH, PARIS, TODAY))
        assertEquals(LocalTime.of(13, 40), UsualHours.learn(dishes, PARIS, TODAY)[Reminder.LUNCH])
    }

    @Test
    fun `rien avant une semaine, ni avec trop peu de jours`() {
        val recent = (1L..6L).map { lunch(daysAgo = it) }
        assertNull(UsualHours.usual(recent, MealMoment.LUNCH, PARIS, TODAY), "moins d'une semaine")

        val sparse = listOf(10L, 8L, 2L).map { lunch(daysAgo = it) }
        assertNull(UsualHours.usual(sparse, MealMoment.LUNCH, PARIS, TODAY), "trois jours seulement")

        val enough = sparse + lunch(daysAgo = 1)
        assertEquals(LocalTime.of(12, 30), UsualHours.usual(enough, MealMoment.LUNCH, PARIS, TODAY))
    }

    @Test
    fun `un repas note le lendemain, hors de la fenetre ou aujourd'hui ne dit rien`() {
        val late = (1L..8L).map { lunch(daysAgo = it, loggedDaysLater = 1) }
        assertNull(UsualHours.usual(late, MealMoment.LUNCH, PARIS, TODAY))

        val old = (UsualHours.WINDOW_DAYS + 1..UsualHours.WINDOW_DAYS + 9).map { lunch(daysAgo = it) }
        assertEquals(emptyMap<Reminder, LocalTime>(), UsualHours.learn(old, PARIS, TODAY))

        val withToday = listOf(10L, 8L, 2L, 0L).map { lunch(daysAgo = it) }
        assertNull(UsualHours.usual(withToday, MealMoment.LUNCH, PARIS, TODAY))
    }

    @Test
    fun `l'heure apprise reste entre 8 h et 21 h 45`() {
        val early = (1L..8L).map { dish(it, LocalTime.of(6, 30), MealMoment.BREAKFAST) }
        assertEquals(LocalTime.of(8, 0), UsualHours.learn(early, PARIS, TODAY)[Reminder.BREAKFAST])

        val late = (1L..8L).map { dish(it, LocalTime.of(21, 30), MealMoment.DINNER) }
        assertEquals(ReminderPacing.LATEST, UsualHours.learn(late, PARIS, TODAY)[Reminder.DINNER])

        val midnight = (1L..8L).map { dish(it, LocalTime.of(23, 30), MealMoment.DINNER) }
        assertEquals(ReminderPacing.LATEST, UsualHours.learn(midnight, PARIS, TODAY)[Reminder.DINNER])
    }

    private fun lunch(
        daysAgo: Long,
        at: LocalTime = LocalTime.of(12, 30),
        id: String = "",
        loggedDaysLater: Long = 0,
    ) = dish(daysAgo, at, MealMoment.LUNCH, id, loggedDaysLater)

    private fun dish(
        daysAgo: Long,
        at: LocalTime,
        moment: MealMoment,
        id: String = "",
        loggedDaysLater: Long = 0,
    ): Dish {
        val date = TODAY.minusDays(daysAgo)
        return Dish(
            id = DishId("$date$id"),
            date = date,
            source = EntrySource.MANUAL,
            loggedAt = date.plusDays(loggedDaysLater).atTime(at).atZone(PARIS).toInstant(),
            entries = emptyList(),
            moment = moment,
        )
    }

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 3, 15)
        val PARIS: ZoneId = ZoneId.of("Europe/Paris")
    }
}
