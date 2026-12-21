package app.hexavore.domain.usecase

import app.hexavore.domain.diary.Dish
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.activeOn
import app.hexavore.domain.nutrition.MacroTotals
import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.JOURNAL_WINDOW_DAYS
import app.hexavore.domain.progress.PerfectDay
import app.hexavore.domain.progress.Points
import java.time.LocalDate

/** Les plats que le journal compte à [today] : sa fenêtre, sans les plats du tour guidé. */
internal fun List<Dish>.inJournal(today: LocalDate): List<Dish> {
    val from = today.minusDays(JOURNAL_WINDOW_DAYS)
    return filter { it.date in from..today && !it.isTourSample() }
}

/**
 * Les journées parfaites déjà closes à [today], selon l'objectif de chaque jour. Le jour en
 * cours n'est jamais compté : sa journée n'est pas close.
 */
internal fun perfectDays(dishes: List<Dish>, goals: List<Goal>, today: LocalDate): Set<LocalDate> =
    dishes.groupBy { it.date }
        .filterKeys { it.isBefore(today) }
        .filterValues { isPerfect(it, goals) }
        .keys

private fun isPerfect(ofDay: List<Dish>, goals: List<Goal>): Boolean {
    val goal = goals.activeOn(ofDay.first().date) ?: return false
    val totals = MacroTotals.of(ofDay.flatMap { it.entries }.map { it.macros })
    return PerfectDay.of(totals, goal.daily, goal.strategy)
}

/**
 * Ce que le journal vaut en points à [today], sans plancher. Un jour ne rapporte que ses
 * [Points.DISHES_PER_DAY] premiers plats ; un jour clos rapporte, une journée parfaite
 * ajoute, et un palier récupéré compte sa récompense.
 */
internal fun journalPoints(dishes: List<Dish>, perfect: Set<LocalDate>, claimed: Set<Badge>, today: LocalDate): Long {
    val perDay = dishes.groupingBy { it.date }.eachCount()
    val closedDays = perDay.keys.count { it.isBefore(today) }
    val paidDishes = perDay.values.sumOf { minOf(it, Points.DISHES_PER_DAY) }
    return paidDishes.toLong() * Points.PER_DISH +
        closedDays.toLong() * Points.PER_LOGGED_DAY +
        perfect.size.toLong() * Points.PER_PERFECT_DAY +
        claimed.sumOf { it.reward.toLong() }
}
