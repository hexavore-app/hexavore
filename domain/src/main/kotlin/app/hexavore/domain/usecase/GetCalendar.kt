package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.goal.Goals
import app.hexavore.domain.goal.activeOn
import app.hexavore.domain.nutrition.MacroTotals
import app.hexavore.domain.progress.PerfectDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

/**
 * Ce qu'une plage de jours a reçu, jour par jour.
 *
 * Une journée sans saisie n'a pas d'entrée : elle n'est jamais comptée à zéro. Pas de `SUM`
 * en SQL, qui perdrait la trace des valeurs inconnues : le domaine totalise.
 */
class GetCalendar(private val diary: DiaryRepository, private val goals: Goals) {
    /**
     * @param from,to bornes incluses.
     * @return les seuls jours qui portent au moins un plat.
     */
    operator fun invoke(from: LocalDate, to: LocalDate): Flow<List<CalendarDay>> =
        combine(diary.observeRange(from, to), goals.observeAll()) { dishes, all ->
            dishes
                .groupBy { it.date }
                .map { (date, ofDay) ->
                    val totals = MacroTotals.of(ofDay.flatMap { dish -> dish.entries }.map { it.macros })
                    // L'objectif qui valait ce jour-la.
                    val goal = all.activeOn(date)
                    CalendarDay(
                        date = date,
                        totals = totals,
                        goal = goal?.daily,
                        // Calculee ici : la strategie vit sur l'objectif, pas sur
                        // `DailyGoal`.
                        perfect = goal != null && PerfectDay.of(totals, goal.daily, goal.strategy),
                    )
                }
                .sortedBy { it.date }
        }
}

/**
 * Une journée du calendrier, qui n'existe que si elle porte un plat. [goal] manque pour une
 * journée antérieure au premier objectif.
 */
data class CalendarDay(
    val date: LocalDate,
    val totals: MacroTotals,
    val goal: DailyGoal?,
    /**
     * La journee est-elle restee dans sa fourchette ([PerfectDay]) ? L'ecran ne le montre
     * que sur les jours passes.
     */
    val perfect: Boolean = false,
)
