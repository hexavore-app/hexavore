package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.DraftLine
import app.hexavore.domain.diary.DraftLineId
import app.hexavore.domain.diary.EntryDraft
import app.hexavore.domain.diary.QuantityUnit
import app.hexavore.domain.diary.momentIn
import app.hexavore.domain.identity.IdGenerator
import app.hexavore.domain.nutrition.NutrientValues
import app.hexavore.domain.time.Clock

/**
 * Rouvre un plat enregistré pour l'écran de validation, avec ses valeurs **figées**, jamais
 * relues d'une fiche. Chaque ligne garde son [EntryId][app.hexavore.domain.diary.EntryId]
 * et reçoit un identifiant de brouillon.
 */
class GetDishDraft(private val diary: DiaryRepository, private val ids: IdGenerator, private val clock: Clock) {
    /** @return `null` si le plat n'existe plus. */
    suspend operator fun invoke(dishId: DishId): EntryDraft? {
        val dish = diary.dish(dishId) ?: return null
        return EntryDraft(
            dishId = dish.id,
            date = dish.date,
            source = dish.source,
            title = dish.title,
            // Le moment retenu a la saisie, ou celui de l'heure du plat : le nom que
            // l'accueil affichait.
            moment = dish.momentIn(clock.zone()),
            // C'est lui qui rallume l'etoile. Il tombera a la premiere ligne touchee.
            favoriteId = dish.favoriteId,
            lines = dish.entries.map { entry ->
                DraftLine(
                    id = DraftLineId(ids.next()),
                    entryId = entry.id,
                    foodId = entry.foodId,
                    name = entry.displayName,
                    quantity = entry.quantity,
                    // L'unite se reconstruit depuis ce qui a ete ecrit, sans relire la
                    // fiche.
                    unit = QuantityUnit.of(entry.unit, entry.grams, entry.quantity),
                    values = NutrientValues.of(entry.macros),
                    reference = DraftLine.referenceOf(NutrientValues.of(entry.macros), entry.grams),
                )
            },
        )
    }

    /**
     * Le même plat, à noter de nouveau aujourd'hui (« Comme hier ») : un brouillon neuf, que
     * la validation enregistre comme un nouveau plat. Comme une copie : sans lien de favori.
     */
    suspend fun again(dishId: DishId): EntryDraft? = invoke(dishId)?.let { draft ->
        draft.copy(
            dishId = null,
            date = clock.today(),
            favoriteId = null,
            lines = draft.lines.map { it.copy(entryId = null) },
        )
    }
}
