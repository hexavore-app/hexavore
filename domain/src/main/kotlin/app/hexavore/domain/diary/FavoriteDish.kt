package app.hexavore.domain.diary

import app.hexavore.domain.food.FoodId
import app.hexavore.domain.nutrition.NutrientValues

@JvmInline
value class FavoriteDishId(val value: String)

/**
 * Un plat enregistré pour être rejoué. Seul endroit où un nom est demandé ; deux favoris ne
 * peuvent pas porter le même, à la casse et aux accents près (index sur le nom normalisé).
 */
data class FavoriteDish(
    val id: FavoriteDishId,
    val name: String,
    val components: List<FavoriteComponent>,
    val useCount: Int = 0,
)

/**
 * Un composant de favori. [foodId] désigne une fiche vivante (le favori suit la fiche
 * courante) ; [values] est toujours enregistré, pour une ligne sans fiche ou une fiche
 * supprimée.
 */
data class FavoriteComponent(
    val foodId: FoodId? = null,
    val name: String,
    val quantity: Double,
    val unit: QuantityUnit,
    val grams: Double,
    val values: NutrientValues,
)
