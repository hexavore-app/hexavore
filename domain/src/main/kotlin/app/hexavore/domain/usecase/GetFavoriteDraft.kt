package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DraftLine
import app.hexavore.domain.diary.DraftLineId
import app.hexavore.domain.diary.EntryDraft
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.FavoriteComponent
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.diary.FavoriteDishes
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodLookup
import app.hexavore.domain.identity.IdGenerator

/**
 * Rejoue un plat favori pour l'écran de validation.
 *
 * Une ligne qui cite une fiche est reconstruite depuis la fiche **courante** : corriger ses
 * flocons corrige les petits-déjeuners à venir. Une fiche disparue laisse les valeurs
 * enregistrées en repli. Le brouillon porte le lien et le nom du favori, et c'est
 * [CreateDraft] qui le date (le jour regardé).
 */
class GetFavoriteDraft(
    private val favorites: FavoriteDishes,
    private val foods: FoodLookup,
    private val create: CreateDraft,
    private val ids: IdGenerator,
) {
    /** @return `null` si le favori a été supprimé entre le choix et l'ouverture. */
    suspend operator fun invoke(id: FavoriteDishId): EntryDraft? {
        val favorite = favorites.byId(id) ?: return null

        val lines = favorite.components.map { it.toLine(DraftLineId(ids.next()), lookUp(it)) }

        // Manuel : rien n'y est devine. Le favori donne son nom au plat.
        return create(EntrySource.MANUAL, lines).copy(favoriteId = favorite.id, title = favorite.name)
    }

    /** La fiche citée, si elle existe encore et si la ligne en citait une. */
    private suspend fun lookUp(component: FavoriteComponent): Food? =
        component.foodId?.let { id -> runCatching { foods.byId(id) }.getOrNull() }
}

/**
 * Une ligne depuis la fiche vivante, ramenée à la quantité du favori, ou depuis les valeurs
 * figées.
 */
private fun FavoriteComponent.toLine(id: DraftLineId, food: Food?): DraftLine = when (food) {
    null -> DraftLine(
        id = id,
        foodId = foodId,
        name = name,
        quantity = quantity,
        unit = unit,
        values = values,
        reference = DraftLine.referenceOf(values, grams),
    )

    else -> DraftLine.of(id, food).measured(quantity, unit)
}
