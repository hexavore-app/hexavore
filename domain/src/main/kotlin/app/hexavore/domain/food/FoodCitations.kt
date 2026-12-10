package app.hexavore.domain.food

/**
 * Combien d'entrées de journal citent une fiche, pour prévenir avant de la supprimer
 * (« utilisée dans 12 entrées »).
 *
 * Port séparé de [FoodStore], adossé au journal des deux côtés : le contrat peut alors
 * vérifier que noter un plat fait monter le compte. Compte les entrées, pas les plats.
 */
fun interface FoodCitations {
    /** Combien d'entrées de journal citent [id]. Zéro si la fiche n'a jamais servi. */
    suspend fun count(id: FoodId): Int
}
