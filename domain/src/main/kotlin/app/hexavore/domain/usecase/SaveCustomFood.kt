package app.hexavore.domain.usecase

import app.hexavore.domain.food.CustomFoodDraft
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodSource
import app.hexavore.domain.food.FoodStore
import app.hexavore.domain.identity.IdGenerator

/**
 * Enregistre un aliment personnel, nouveau ou corrigé. N'écrit que dans le catalogue : le
 * journal, figé, n'est jamais touché.
 */
class SaveCustomFood(private val store: FoodStore, private val ids: IdGenerator) {
    /** @throws IllegalArgumentException si la fiche n'a ni nom ni énergie. */
    suspend operator fun invoke(draft: CustomFoodDraft): FoodId {
        require(draft.complete) { "Fiche incomplete : un aliment personnel demande un nom et une energie." }

        return store.save(
            Food(
                id = draft.id ?: FoodId(ids.next()),
                source = FoodSource.CUSTOM,
                // Le code-barres sert de reference : le prochain scan retrouvera la fiche.
                sourceRef = draft.barcode?.value,
                name = draft.name.trim(),
                // Une marque vide est une absence de marque, pas une marque vide.
                brand = draft.brand.trim().ifBlank { null },
                per100g = draft.per100g,
                defaultServingG = draft.defaultServingG,
            ),
        )
    }
}
