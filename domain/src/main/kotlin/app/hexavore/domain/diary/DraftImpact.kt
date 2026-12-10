package app.hexavore.domain.diary

import app.hexavore.domain.nutrition.Macro

/**
 * Ce que la saisie en cours coûtera à la journée, en calories seulement : à la validation,
 * la question est « est-ce que ça rentre ».
 *
 * @property remainingKcal ce qui restera après enregistrement, négatif en cas de
 *   dépassement. `null` sans objectif.
 */
data class DraftImpact(val draftKcal: Double, val remainingKcal: Double?)

/**
 * L'impact d'un brouillon. Le plat modifié est retiré du total avant d'ajouter le
 * brouillon, pour ne pas le compter deux fois.
 */
fun DaySummary.impactOf(draft: EntryDraft): DraftImpact {
    val consumed = totals[Macro.CALORIES].value
    val replaced = dishes.firstOrNull { it.dish.id == draft.dishId }?.totals?.get(Macro.CALORIES)?.value ?: 0.0

    return DraftImpact(
        draftKcal = draft.kcal,
        remainingKcal = goal?.let { it.kcal - (consumed - replaced + draft.kcal) },
    )
}
