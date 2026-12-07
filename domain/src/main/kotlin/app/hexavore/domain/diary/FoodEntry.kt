package app.hexavore.domain.diary

import app.hexavore.domain.food.FoodId
import app.hexavore.domain.nutrition.Macros

@JvmInline
value class EntryId(val value: String)

/**
 * Un aliment d'un plat. [macros] et [displayName] sont **figés** à l'enregistrement : une
 * fiche reformulée ou supprimée ne réécrit pas le journal.
 */
data class FoodEntry(
    val id: EntryId,
    val dishId: DishId,
    /**
     * La fiche d'origine, ou `null`. Provenance seulement (« Récents », ré-ajout) : les
     * valeurs ne s'y relisent jamais.
     */
    val foodId: FoodId? = null,
    val displayName: String,
    val quantity: Double,
    val unit: String,
    val grams: Double,
    val macros: Macros,
)
