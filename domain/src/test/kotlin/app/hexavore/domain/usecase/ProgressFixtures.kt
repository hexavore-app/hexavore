package app.hexavore.domain.usecase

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
import java.time.LocalDate
import java.time.ZoneOffset

/** Un repas par jour, du premier au dernier jour donnés, pour que la série tienne. */
internal fun loggedEveryDay(first: LocalDate, last: LocalDate): List<Dish> =
    generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.map { dishOn(it) }.toList()

internal fun dishOn(date: LocalDate): Dish = Dish(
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

/** Un objectif commencé un an avant [today] : la progression le prend en compte. */
internal fun progressGoal(today: LocalDate): Goal = Goal(
    id = GoalId("objectif"),
    startedAt = today.minusYears(1),
    origin = GoalOrigin.CALCULATED,
    strategy = GoalStrategy.LOSE,
    daily = DailyGoal(kcal = 2000.0, protein = 120.0, carbs = 220.0, sugars = 50.0, fat = 67.0, fiber = 30.0),
)
