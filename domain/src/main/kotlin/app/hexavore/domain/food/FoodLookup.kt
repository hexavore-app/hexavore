package app.hexavore.domain.food

/**
 * Retrouver une fiche par son identifiant, pour l'écran de validation qui le reçoit par sa
 * route.
 */
fun interface FoodLookup {
    /** @return `null` si la fiche a été supprimée entre-temps. */
    suspend fun byId(id: FoodId): Food?
}
