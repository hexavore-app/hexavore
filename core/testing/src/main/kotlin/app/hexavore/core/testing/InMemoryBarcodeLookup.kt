package app.hexavore.core.testing

import app.hexavore.domain.food.Barcode
import app.hexavore.domain.food.BarcodeLookup
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodSource

/**
 * Le catalogue en mémoire vu par le scanner. Lit la réserve vivante, pour voir ses propres
 * écritures, et échoue quand le catalogue est déclaré illisible, comme `RoomBarcodeLookup`.
 */
class InMemoryBarcodeLookup(private val catalogue: InMemoryFoodCatalog) : BarcodeLookup {
    override suspend fun byBarcode(code: Barcode): Food? {
        check(!catalogue.failure) { "Catalogue illisible" }
        return byBarcodeIn(catalogue.all, code)
    }
}

private fun byBarcodeIn(catalogue: List<Food>, code: Barcode): Food? = catalogue
    // Un code de la table de l'ANSES n'est pas un code-barres.
    .filter { it.sourceRef == code.value && it.source != FoodSource.CIQUAL }
    // Ce que l'utilisateur a saisi lui-meme passe devant un produit en cache.
    .minByOrNull { if (it.source == FoodSource.CUSTOM) 0 else 1 }
