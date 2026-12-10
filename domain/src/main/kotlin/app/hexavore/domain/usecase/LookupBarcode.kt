package app.hexavore.domain.usecase

import app.hexavore.domain.food.Barcode
import app.hexavore.domain.food.BarcodeLookup
import app.hexavore.domain.food.FoodStore
import app.hexavore.domain.food.ProductLookup
import app.hexavore.domain.food.ProductSource

/**
 * Ce qu'un code-barres désigne : le catalogue d'abord, le réseau ensuite, ce qui rend le
 * second scan instantané et hors ligne.
 *
 * Une fiche récupérée est versée au catalogue tout de suite, sans attendre qu'un plat la
 * cite, pour ne pas la redemander. Elle n'entre pas dans « Récents » pour autant.
 */
class LookupBarcode(
    private val catalogue: BarcodeLookup,
    private val products: ProductSource,
    private val store: FoodStore,
) {
    suspend operator fun invoke(code: Barcode): ProductLookup =
        catalogue.byBarcode(code)?.let(ProductLookup::Found) ?: fetch(code)

    /**
     * La fiche récupérée, versée au catalogue et rendue telle qu'elle y est (identifiant
     * définitif).
     */
    private suspend fun fetch(code: Barcode): ProductLookup = when (val found = products.byBarcode(code)) {
        is ProductLookup.Found -> ProductLookup.Found(store.place(found.food))
        else -> found
    }
}
