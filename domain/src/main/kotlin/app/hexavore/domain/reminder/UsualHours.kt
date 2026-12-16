package app.hexavore.domain.reminder

import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.MealMoment
import app.hexavore.domain.diary.momentIn
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * L'heure d'un rappel de repas, apprise du journal : 45 minutes après l'heure où ce repas
 * est noté d'habitude. Une semaine d'abord, et ce repas noté au moins [MIN_DAYS] jours, sinon
 * l'heure par défaut reste.
 */
object UsualHours {
    /** Les jours relus. */
    const val WINDOW_DAYS = 28L
    const val MIN_DAYS = 4
    private const val FIRST_WEEK = 7L
    private const val AFTER_MINUTES = 45L

    /** L'heure de chaque rappel de repas qui en a une. */
    fun learn(dishes: List<Dish>, zone: ZoneId, today: LocalDate): Map<Reminder, LocalTime> =
        Reminder.entries.mapNotNull { reminder ->
            reminder.moment?.let { moment -> usual(dishes, moment, zone, today)?.let { reminder to remind(it) } }
        }.toMap()

    /**
     * La médiane des heures où ce repas a été noté **le jour même** (un dîner noté le
     * lendemain matin ne dit rien de l'heure du dîner), une par jour : la première.
     */
    fun usual(dishes: List<Dish>, moment: MealMoment, zone: ZoneId, today: LocalDate): LocalTime? {
        val from = today.minusDays(WINDOW_DAYS)
        val perDay = dishes
            .filter { it.date.isBefore(today) && !it.date.isBefore(from) && it.momentIn(zone) == moment }
            .map { it.date to it.loggedAt.atZone(zone) }
            .filter { (date, at) -> at.toLocalDate() == date }
            .groupBy({ it.first }, { it.second.toLocalTime() })
            .mapValues { (_, times) -> times.min() }

        val settled = perDay.size >= MIN_DAYS && perDay.keys.min() <= today.minusDays(FIRST_WEEK)
        return if (settled) perDay.values.sorted().let { it[it.size / 2] } else null
    }

    private fun remind(usual: LocalTime): LocalTime {
        val later = usual.plusMinutes(AFTER_MINUTES)
        // Un repas note vers 23 h 30 ferait le tour du cadran.
        if (later.isBefore(usual)) return ReminderPacing.LATEST
        return later.coerceIn(ReminderPacing.EARLIEST, ReminderPacing.LATEST)
    }
}
