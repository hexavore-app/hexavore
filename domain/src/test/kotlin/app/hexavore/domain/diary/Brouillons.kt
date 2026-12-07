package app.hexavore.domain.diary

import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.NutrientValues
import java.time.LocalDate

/** Le 15 mars 2026, la journée de référence de tous les tests du journal. */
internal val JOUR: LocalDate = LocalDate.of(2026, 3, 15)

/** Une ligne complète. Un test qui veut un trou le demande, pour qu'on le voie. */
internal fun ligne(
    id: String,
    nom: String = "Riz",
    quantite: Double? = 150.0,
    unite: QuantityUnit = QuantityUnit.Gram,
    entryId: EntryId? = null,
    foodId: FoodId? = null,
    kcal: Double? = 195.0,
    fibres: Double? = 1.2,
    fiche: Food? = null,
    corrigees: Set<Macro> = emptySet(),
) = DraftLine(
    id = DraftLineId(id),
    entryId = entryId,
    foodId = foodId ?: fiche?.id,
    food = fiche,
    name = nom,
    quantity = quantite,
    unit = unite,
    values = NutrientValues(kcal = kcal, protein = 4.0, carbs = 42.0, sugars = 0.2, fat = 0.5, fiber = fibres),
    edited = corrigees,
)

internal fun brouillon(
    vararg lignes: DraftLine,
    dishId: DishId? = null,
    source: EntrySource = EntrySource.MANUAL,
    date: LocalDate = JOUR,
    favoriteId: FavoriteDishId? = null,
    title: String? = null,
    // Midi, comme `FixedClock.atNoon`.
    moment: MealMoment = MealMoment.LUNCH,
) = EntryDraft(
    dishId = dishId,
    date = date,
    source = source,
    lines = lignes.toList(),
    favoriteId = favoriteId,
    title = title,
    moment = moment,
)
