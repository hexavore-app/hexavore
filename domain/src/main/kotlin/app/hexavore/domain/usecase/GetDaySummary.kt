package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DaySummary
import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.DishSummary
import app.hexavore.domain.diary.titles
import app.hexavore.domain.goal.Goals
import app.hexavore.domain.nutrition.MacroTotals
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

        DaySummary(
            date = date,
            zone = zone,
            goal = goal?.daily,
            // Depuis les lignes, pour garder la trace des valeurs inconnues.
            totals = MacroTotals.of(dishes.flatMap { it.entries }.map { it.macros }),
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
