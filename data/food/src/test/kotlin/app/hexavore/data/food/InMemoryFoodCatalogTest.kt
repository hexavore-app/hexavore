package app.hexavore.data.food

import app.hexavore.core.testing.InMemoryBarcodeLookup
import app.hexavore.core.testing.InMemoryFoodCatalog
import app.hexavore.domain.food.Food

/** Le contrat joué sur le faux, à côté du vrai. */
class InMemoryFoodCatalogTest : FoodCatalogContract() {
    override fun catalogue(stored: List<Food>, reference: List<Food>): FoodCatalogView<*> {
        val catalogue = InMemoryFoodCatalog(initial = stored, reference = reference)
        return FoodCatalogView(catalogue, InMemoryBarcodeLookup(catalogue))
    }
}
