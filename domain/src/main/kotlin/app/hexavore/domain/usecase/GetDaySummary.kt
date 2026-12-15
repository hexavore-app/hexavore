package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DaySummary
import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.DishSummary
import app.hexavore.domain.diary.titles
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.Goals
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.MacroGoalKind
import app.hexavore.domain.nutrition.MacroTotals
import app.hexavore.domain.progress.PerfectDay
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

/**
 * Le résumé d'une journée : ses plats, leurs apports, et l'objectif **qui valait ce
 * jour-là** (`null` avant le premier). Le jour par défaut vient de [Clock].
 */
class GetDaySummary(private val diary: DiaryRepository, private val goals: Goals, private val clock: Clock) {
    /**
     * @param date la journée, par défaut celle de l'horloge à chaque appel : un écran
     *   ouvert la nuit passe au lendemain.
     */
    operator fun invoke(date: LocalDate = clock.today()): Flow<DaySummary> = combine(
        diary.observeDay(date),
        goals.observeGoalOn(date),
        // L'objectif courant, pour savoir s'il en existe un : distingue une journee
        // anterieure au premier objectif d'une installation sans objectif.
        goals.observeCurrent(),
    ) { dishes, goal, current ->
        val zone = clock.zone()
        // Les titres se calculent ensemble : le rang est une propriete de la journee.
        val titres = dishes.titles(zone)

        // Depuis les lignes, pour garder la trace des valeurs inconnues.
        val totals = MacroTotals.of(dishes.flatMap { it.entries }.map { it.macros })

        DaySummary(
            date = date,
            zone = zone,
            goal = goal?.daily,
            totals = totals,
            inRange = goal?.let { targetsInRange(totals, it) }.orEmpty(),
            perfect = goal != null && PerfectDay.of(totals, goal.daily, goal.strategy),
            dishes =
            dishes.mapIndexed { index, dish ->
                DishSummary(
                    dish = dish,
                    totals = MacroTotals.of(dish.entries.map { it.macros }),
                    title = titres[index],
                )
            },
            beforeFirstGoal = goal == null && current != null,
        )
    }
}

/** Les cibles dans leur fourchette ; une cible à zéro ne se juge pas, donc ne luit pas. */
private fun targetsInRange(totals: MacroTotals, goal: Goal): Set<Macro> = Macro.entries
    .filter { it.goal == MacroGoalKind.TARGET && goal.daily[it] > 0.0 }
    .filter { PerfectDay.within(totals[it].value, goal.daily[it], it, goal.strategy) }
    .toSet()
