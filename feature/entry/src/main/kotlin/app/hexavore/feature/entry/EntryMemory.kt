package app.hexavore.feature.entry

import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.DraftLineId
import app.hexavore.domain.diary.EntryId
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.diary.MealMoment
import app.hexavore.domain.diary.PhotoFile
import app.hexavore.domain.diary.QuantityUnit
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.nutrition.Macro
import kotlinx.serialization.Serializable
import java.time.LocalDate

/**
 * Ce que la validation garde pour survivre à la mort du processus : le formulaire tapé
 * (« 12, » reste « 12, ») et celui d'ouverture (pour savoir si quitter perd quelque chose).
 * Le chemin de la photo, pas ses octets. Des types à part : `Food` et `Suggestion` ne sont
 * pas sérialisables. Un nom d'énumération inconnu rend la mémoire illisible, et l'écran
 * repart de sa route.
 */
@Serializable
internal data class EntryMemory(
    val form: FormMemoryState,
    val opened: FormMemoryState? = null,
    val photo: String? = null,
    val photoRemoved: Boolean = false,
    val photoChoices: Int = 0,
    /** Le formulaire d'avant une reprise par l'IA, tant qu'on peut l'annuler. */
    val beforeRevision: FormMemoryState? = null,
)

/** La mémoire relue, dans les types de l'écran. */
internal data class RecalledEntry(
    val form: EntryForm,
    val opened: EntryForm?,
    val photo: PhotoFile?,
    val photoRemoved: Boolean,
    val photoChoices: Int,
    val beforeRevision: EntryForm?,
)

internal fun EntryMemory.recalled(): RecalledEntry = RecalledEntry(
    form = form.toForm(),
    opened = opened?.toForm(),
    photo = photo?.let(::PhotoFile),
    photoRemoved = photoRemoved,
    photoChoices = photoChoices,
    beforeRevision = beforeRevision?.toForm(),
)

@Serializable
internal data class FormMemoryState(
    val dishId: String? = null,
    val date: Long,
    val source: String,
    val lines: List<LineMemory>,
    val favoriteId: String? = null,
    val title: String? = null,
    val moment: String,
    val request: String? = null,
)

internal fun EntryForm.toMemory() = FormMemoryState(
    dishId = dishId?.value,
    date = date.toEpochDay(),
    source = source.name,
    lines = lines.map { it.toMemory() },
    favoriteId = favoriteId?.value,
    title = title,
    moment = moment.name,
    request = request,
)

private fun FormMemoryState.toForm() = EntryForm(
    dishId = dishId?.let(::DishId),
    date = LocalDate.ofEpochDay(date),
    source = EntrySource.valueOf(source),
    lines = lines.map { it.toLine() },
    favoriteId = favoriteId?.let(::FavoriteDishId),
    title = title,
    moment = MealMoment.valueOf(moment),
    request = request,
)

@Serializable
internal data class LineMemory(
    val id: String,
    val entryId: String? = null,
    val foodId: String? = null,
    val food: FoodMemory? = null,
    val name: String = "",
    val quantity: String = "",
    val unit: UnitMemory = UnitMemory.GRAM,
    val macros: Map<String, String> = emptyMap(),
    val servings: List<UnitMemory> = emptyList(),
    val reference: ValuesMemory? = null,
    val edited: Set<String> = emptySet(),
    val estimated: Set<String> = emptySet(),
    val revision: Int = 0,
    val substitutions: Int = 0,
    val suggestion: SuggestionMemory? = null,
)

private fun EntryFormLine.toMemory() = LineMemory(
    id = id.value,
    entryId = entryId?.value,
    foodId = foodId?.value,
    food = food?.toMemory(),
    name = name,
    quantity = quantity,
    unit = unit.toMemory(),
    macros = macros.mapKeys { (macro, _) -> macro.name },
    servings = servings.map { it.toMemory() },
    reference = reference?.toMemory(),
    edited = edited.mapTo(mutableSetOf()) { it.name },
    estimated = estimated.mapTo(mutableSetOf()) { it.name },
    revision = revision,
    substitutions = substitutions,
    suggestion = suggestion?.toMemory(),
)

private fun LineMemory.toLine() = EntryFormLine(
    id = DraftLineId(id),
    entryId = entryId?.let(::EntryId),
    foodId = foodId?.let(::FoodId),
    food = food?.toFood(),
    name = name,
    quantity = quantity,
    unit = unit.toUnit(),
    macros = macros.mapKeys { (name, _) -> Macro.valueOf(name) },
    servings = servings.map { QuantityUnit.Serving(it.code, it.grams) },
    reference = reference?.toValues(),
    edited = edited.mapTo(mutableSetOf(), Macro::valueOf),
    estimated = estimated.mapTo(mutableSetOf(), Macro::valueOf),
    revision = revision,
    substitutions = substitutions,
    suggestion = suggestion?.toSuggestion(),
)
