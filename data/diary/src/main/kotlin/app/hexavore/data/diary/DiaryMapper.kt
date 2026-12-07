package app.hexavore.data.diary

import app.hexavore.core.database.dao.DishWithEntries
import app.hexavore.core.database.entity.DishEntity
import app.hexavore.core.database.entity.FoodEntryEntity
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntryId
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.diary.FoodEntry
import app.hexavore.domain.diary.MealMoment
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.nutrition.Macros
import java.time.Instant
import java.time.LocalDate

/** Les tables vers le domaine : aucun type Room ne remonte au-delà. */
fun DishWithEntries.toDomain(): Dish {
    val id = DishId(dish.id)
    return Dish(
        id = id,
        date = LocalDate.parse(dish.date),
        source = dish.source.toEntrySource(),
        loggedAt = Instant.ofEpochMilli(dish.loggedAt),
        entries = entries.map { it.toDomain(id) },
        favoriteId = dish.favoriteId?.let(::FavoriteDishId),
        title = dish.title,
        moment = dish.moment?.toMealMoment(),
    )
}

private fun FoodEntryEntity.toDomain(dishId: DishId) = FoodEntry(
    id = EntryId(id),
    dishId = dishId,
    foodId = foodId?.let(::FoodId),
    displayName = displayName,
    quantity = quantity,
    unit = unit,
    grams = grams,
    // Inconnu reste `null`.
    macros = Macros(
        kcal = kcal,
        protein = proteinG,
        carbs = carbG,
        sugars = sugarG,
        fat = fatG,
        fiber = fiberG,
    ),
)

/**
 * Une source inconnue retombe sur [EntrySource.MANUAL], qui n'invente aucune provenance
 * automatique.
 */
private fun String.toEntrySource(): EntrySource =
    EntrySource.entries.firstOrNull { it.name == this } ?: EntrySource.MANUAL

/** Un moment inconnu rend `null` : l'heure décide, comme pour un plat d'avant les moments. */
private fun String.toMealMoment(): MealMoment? = MealMoment.entries.firstOrNull { it.name == this }

/**
 * Le domaine vers les tables. [now] sert de création et de modification ; le DAO garde la
 * création existante.
 */
fun Dish.toEntity(now: Long) = DishEntity(
    id = id.value,
    date = date.toString(),
    source = source.name,
    loggedAt = loggedAt.toEpochMilli(),
    favoriteId = favoriteId?.value,
    title = title,
    moment = moment?.name,
    createdAt = now,
    updatedAt = now,
)

fun FoodEntry.toEntity(now: Long) = FoodEntryEntity(
    id = id.value,
    dishId = dishId.value,
    foodId = foodId?.value,
    displayName = displayName,
    quantity = quantity,
    unit = unit,
    grams = grams,
    kcal = macros.kcal,
    // Inconnu reste `null`.
    proteinG = macros.protein,
    carbG = macros.carbs,
    sugarG = macros.sugars,
    fatG = macros.fat,
    fiberG = macros.fiber,
    createdAt = now,
    updatedAt = now,
)
