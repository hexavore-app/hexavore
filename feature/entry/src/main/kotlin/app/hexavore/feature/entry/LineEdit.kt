package app.hexavore.feature.entry

import app.hexavore.domain.diary.QuantityUnit
import app.hexavore.domain.food.Food
import app.hexavore.domain.nutrition.Macro

/**
 * Ce qu'une interaction peut changer sur une ligne. Un type fermé : une nouvelle variante
 * ne compile pas tant que le `when` ne la traite pas.
 */
internal sealed interface LineEdit {
    data class Name(val value: String) : LineEdit

    data class Quantity(val value: String) : LineEdit

    /** L'unité dans laquelle la quantité est exprimée. */
    data class Measurement(val value: QuantityUnit) : LineEdit

    data class MacroValue(val macro: Macro, val value: String) : LineEdit

    /** Une alternative proposée, choisie. */
    data class Substitute(val food: Food) : LineEdit

    /**
     * Le calcul de l'énergie, accepté. Sans valeur : la ligne recalcule, l'écran n'est
     * jamais la source d'une valeur.
     */
    data object AcceptEnergy : LineEdit
}

/** Applique une modification, sans état ni coroutine. */
internal fun EntryFormLine.apply(edit: LineEdit): EntryFormLine = when (edit) {
    is LineEdit.Name -> copy(name = edit.value)
    // Une valeur ecrite a la main se marque et cesse de suivre.
    is LineEdit.Quantity -> remeasured(edit.value)
    is LineEdit.Measurement -> remeasured(quantity, edit.value)
    is LineEdit.MacroValue -> copy(
        macros = macros + (edit.macro to edit.value),
        edited = edited + edit.macro,
        // Elle n'est plus estimee (comme `DraftLine.corrected`).
        estimated = estimated - edit.macro,
    )
    is LineEdit.Substitute -> substituted(edit.food)
    // Une energie calculee se marque comme une saisie.
    LineEdit.AcceptEnergy -> withComputedEnergy()
}
