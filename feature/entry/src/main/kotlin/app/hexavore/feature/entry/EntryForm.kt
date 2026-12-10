package app.hexavore.feature.entry

import app.hexavore.core.designsystem.component.asDecimalText
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.DraftLine
import app.hexavore.domain.diary.DraftLineId
import app.hexavore.domain.diary.EntryDraft
import app.hexavore.domain.diary.EntryId
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.diary.MealMoment
import app.hexavore.domain.diary.QuantityUnit
import app.hexavore.domain.diary.Suggestion
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.NutrientValues
import app.hexavore.domain.profile.UnitSystem
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Le brouillon tel que les champs le portent : du texte, pas des nombres. Un `Double`
 * reformaterait « 12, » en « 12 » et l'on ne pourrait jamais taper « 12,5 ». La conversion
 * vers [EntryDraft] se fait à chaque recomposition : le domaine reste seul juge de
 * l'enregistrement.
 */
internal data class EntryForm(
    val dishId: DishId?,
    val date: LocalDate,
    val source: EntrySource,
    val lines: List<EntryFormLine>,
    /**
     * Le favori rejoué ou rattaché, qui allume l'étoile. Il tombe dès qu'une ligne est
     * touchée.
     */
    val favoriteId: FavoriteDishId? = null,
    /**
     * Le titre écrit à la main, `null` tant que le champ n'a pas été touché : le nom du
     * [moment] affiché est proposé, pas saisi.
     */
    val title: String? = null,
    /** Le moment du plat. Les quatre pastilles le changent, et effacent [title]. */
    val moment: MealMoment,
    /** Ce que l'utilisateur avait écrit au modèle, pour une reprise. */
    val request: String? = null,
) {
    fun toDraft(): EntryDraft = EntryDraft(
        dishId = dishId,
        date = date,
        source = source,
        lines = lines.map { it.toDraftLine() },
        favoriteId = favoriteId,
        title = title,
        moment = moment,
        request = request,
    )

    /**
     * Une ligne a bougé : le lien vers le favori tombe, sans se rétablir en revenant en
     * arrière.
     */
    fun update(id: DraftLineId, transform: (EntryFormLine) -> EntryFormLine): EntryForm =
        copy(lines = lines.map { if (it.id == id) transform(it) else it }, favoriteId = null)

    companion object {
        fun of(draft: EntryDraft): EntryForm = EntryForm(
            dishId = draft.dishId,
            date = draft.date,
            source = draft.source,
            lines = draft.lines.map(EntryFormLine::of),
            favoriteId = draft.favoriteId,
            title = draft.title,
            moment = draft.moment,
            request = draft.request,
        )
    }
}

/**
 * Une ligne saisissable. [macros] indexe les six champs par [Macro]. Un champ vide vaut
 * inconnu, jamais zéro.
 */
internal data class EntryFormLine(
    val id: DraftLineId,
    val entryId: EntryId? = null,
    val foodId: FoodId? = null,
    /**
     * La fiche d'où vient la ligne, quand elle n'est pas encore au catalogue :
     * l'enregistrement doit la verser avant de la citer (cas de l'IA, qui ne verse rien).
     */
    val food: Food? = null,
    val name: String = "",
    val quantity: String = "",
    val unit: QuantityUnit = QuantityUnit.Gram,
    val macros: Map<Macro, String> = emptyMap(),
    /** Les portions que propose la fiche d'origine. Vide pour une ligne tapée à la main. */
    val servings: List<QuantityUnit.Serving> = emptyList(),
    val reference: NutrientValues? = null,
    val edited: Set<Macro> = emptySet(),
    /**
     * Les valeurs venues d'une fiche completee par un modele : un contour en pointilles,
     * qui tombe des qu'on y touche.
     */
    val estimated: Set<Macro> = emptySet(),
    /**
     * Combien de fois la quantité a recalculé les valeurs. Clé de composition des six
     * champs de valeur, qui tiennent leur texte : un recalcul les reconstruit, une frappe
     * laisse le curseur en place.
     */
    val revision: Int = 0,
    /**
     * Combien de fois la ligne a changé d'aliment. Clé de toute la ligne, nom et quantité
     * compris ; [revision] ne reconstruit pas le champ de quantité qu'on tape.
     */
    val substitutions: Int = 0,
    /** Ce qu'un modèle a proposé pour cette ligne. Tombe dès qu'on choisit une autre fiche. */
    val suggestion: Suggestion? = null,
) {
    /**
     * Les unités proposées, lues du domaine : une copie de la règle ici a déjà laissé « 1
     * bol » disparaître.
     */
    fun units(system: UnitSystem): List<QuantityUnit> = toDraftLine().units(system)

    /** Comparée par code, comme [units] : un bol dont le poids a changé reste le même bol. */
    fun chose(unit: QuantityUnit): Boolean = this.unit.code == unit.code

    fun toDraftLine(): DraftLine = DraftLine(
        id = id,
        entryId = entryId,
        foodId = foodId,
        food = food,
        name = name,
        quantity = number(quantity),
        unit = unit,
        // Chaque champ descend seul : une energie inconnue (feta, capres) n'emporte pas les
        // autres.
        values = NutrientValues(
            kcal = macroValue(Macro.CALORIES),
            protein = macroValue(Macro.PROTEIN),
            carbs = macroValue(Macro.CARBS),
            sugars = macroValue(Macro.SUGARS),
            fat = macroValue(Macro.FAT),
            fiber = macroValue(Macro.FIBER),
        ),
        servings = servings,
        reference = reference,
        edited = edited,
        estimated = estimated,
        suggestion = suggestion,
    )

    /**
     * La quantité a changé : les valeurs non corrigées suivent (règle du domaine), et les
     * champs se reconstruisent.
     */
    fun remeasured(quantity: String, unit: QuantityUnit = this.unit): EntryFormLine {
        val recomputed = toDraftLine().measured(number(quantity), unit)
        val fields = Macro.entries.associateWith { recomputed.values[it].asWholeField() }

        // Par le texte des champs : un arrondi identique ne reconstruit rien.
        return when (fields) {
            macros -> copy(quantity = quantity, unit = unit)
            else -> copy(quantity = quantity, unit = unit, macros = fields, revision = revision + 1)
        }
    }

    /**
     * La même ligne sur une autre fiche : la quantité reste, les valeurs suivent,
     * [suggestion] tombe, [revision] avance.
     */
    fun substituted(food: Food): EntryFormLine {
        val replaced = DraftLine.of(id, food).measured(number(quantity), unit)
        return of(replaced).copy(
            entryId = entryId,
            revision = revision + 1,
            substitutions = substitutions + 1,
            suggestion = null,
        )
    }

    private fun macroValue(macro: Macro): Double? = number(macros[macro].orEmpty())

    companion object {
        fun of(line: DraftLine): EntryFormLine = EntryFormLine(
            id = line.id,
            entryId = line.entryId,
            foodId = line.foodId,
            food = line.food,
            name = line.name,
            quantity = line.quantity.asField(),
            unit = line.unit,
            macros = Macro.entries.associateWith { line.values[it].asWholeField() },
            servings = line.servings,
            reference = line.reference,
            edited = line.edited,
            estimated = line.estimated,
            suggestion = line.suggestion,
        )
    }
}

/** Un nombre au point ou à la virgule, selon le clavier. Vide rend `null`. */
private fun number(text: String): Double? = text
    .trim()
    .replace(',', '.')
    .toDoubleOrNull()

/**
 * Un nombre pour un champ : sans décimale inutile, au séparateur de la langue, trois
 * décimales au plus.
 */
private fun Double?.asField(): String = this?.asDecimalText(fractionDigits = FIELD_FRACTION_DIGITS).orEmpty()

private const val FIELD_FRACTION_DIGITS = 3

/**
 * Une valeur nutritionnelle arrondie à l'entier à l'aller : ce qui s'affiche est ce qui
 * s'enregistre. `null` reste vide.
 */
private fun Double?.asWholeField(): String = this?.roundToInt()?.toString().orEmpty()

/**
 * Ce qui manque pour enregistrer : nom, quantité, énergie. L'ordre est celui de l'écran ;
 * on désigne le premier manque.
 */
internal enum class MissingField {
    NAME,
    QUANTITY,
    CALORIES,
}

/** Le premier champ manquant de cette ligne, ou `null` si elle est enregistrable. */
internal val EntryFormLine.missing: MissingField?
    get() = when {
        name.isBlank() -> MissingField.NAME
        (number(quantity) ?: 0.0) <= 0.0 -> MissingField.QUANTITY
        number(macros[Macro.CALORIES].orEmpty()) == null -> MissingField.CALORIES
        else -> null
    }
