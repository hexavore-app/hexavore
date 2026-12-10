package app.hexavore.domain.food

import app.hexavore.domain.nutrition.NutrientValues

/**
 * Le formulaire d'aliment personnel. Distinct de [Food] : pas encore d'identifiant, et des
 * champs incomplets.
 */
data class CustomFoodDraft(
    /** `null` pour une création ; renseigné quand on modifie une fiche existante. */
    val id: FoodId? = null,
    val name: String = "",
    val brand: String = "",
    /** Les six teneurs pour 100 g. Seule l'énergie est exigée. */
    val per100g: NutrientValues = NutrientValues(),
    /** Quantité proposée à l'ouverture. `null` vaut 100 g. */
    val defaultServingG: Double? = null,
    /**
     * Le code-barres, quand la fiche naît d'un scan infructueux : le produit devient alors
     * scannable hors ligne. Un [Barcode], pour être le même que le prochain scan.
     */
    val barcode: Barcode? = null,
) {
    /**
     * `true` avec un nom et une énergie. Les cinq autres valeurs restent facultatives (vide
     * = inconnu), pour qu'on ne remplisse pas de zéros.
     */
    val complete: Boolean get() = name.isNotBlank() && per100g.kcal != null
}
