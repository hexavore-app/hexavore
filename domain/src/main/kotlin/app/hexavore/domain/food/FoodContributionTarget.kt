package app.hexavore.domain.food

import app.hexavore.domain.nutrition.NutrientValues

/**
 * Où reverser une fiche saisie à la main : la seule écriture publique de l'application,
 * d'où la prudence de ce fichier. Hors d'Europe, le produit absent d'Open Food Facts est le
 * cas courant. Aucune exception ne franchit ce port.
 */
fun interface FoodContributionTarget {
    /**
     * Envoie [contribution] sous l'identité de [account], passé à l'appel plutôt que gardé
     * par l'implémentation.
     */
    suspend fun contribute(contribution: FoodContribution, account: OffAccount): ContributionOutcome
}

/**
 * Le compte de l'utilisateur, jamais un compte de l'application (son mot de passe serait
 * dans l'APK publique). L'identifiant est un nom d'utilisateur, pas une adresse
 * électronique.
 */
data class OffAccount(val userId: String, val password: String) {
    /** `true` quand les deux champs sont renseignés. Un compte à moitié saisi n'ouvre rien. */
    val usable: Boolean get() = userId.isNotBlank() && password.isNotBlank()

    /**
     * Ni le mot de passe ni l'identifiant ne s'impriment : l'identifiant est la moitié du
     * secret.
     */
    override fun toString(): String = "OffAccount(redacted)"
}

/**
 * Ce qui part, et rien d'autre : ni compteurs d'usage, ni valeurs estimées par un modèle.
 * [FoodContribution.of] tient la règle.
 */
data class FoodContribution(
    val barcode: Barcode,
    val name: String,
    val brand: String?,
    /** Les six teneurs pour 100 g. Celles qui manquent ne partent pas. */
    val per100g: NutrientValues,
    /** Le poids d'une portion, quand la fiche en déclare un. */
    val servingGrams: Double?,
) {
    companion object {
        /**
         * La contribution de cette fiche, ou `null` : il faut un code-barres valide, une
         * fiche personnelle, aucune valeur estimée et un nom.
         */
        fun of(food: Food): FoodContribution? {
            val barcode = food.sourceRef?.let(Barcode::of)
            val contributable = food.source == FoodSource.CUSTOM &&
                food.estimated.isEmpty() &&
                food.name.isNotBlank()

            return when {
                barcode == null || !contributable -> null
                else -> FoodContribution(
                    barcode = barcode,
                    name = food.name.trim(),
                    brand = food.brand?.trim()?.takeIf { it.isNotEmpty() },
                    per100g = food.per100g,
                    servingGrams = food.defaultServing?.grams ?: food.defaultServingG,
                )
            }
        }
    }
}

/**
 * Ce que le service peut répondre ; chaque cas appelle une conduite (réessayer, corriger
 * son compte, attendre, renoncer).
 */
sealed interface ContributionOutcome {
    /** La fiche est passée. Elle est publique, et elle ne se reprend pas. */
    data object Sent : ContributionOutcome

    /**
     * Le compte a été refusé : corriger l'identifiant (souvent une adresse électronique) ou
     * le mot de passe.
     */
    data object Rejected : ContributionOutcome

    /** La question n'a pas pu être posée : hors ligne, ou le service ne répond pas. */
    data object Unreachable : ContributionOutcome

    /** Le service a refusé la fiche ; [reason] est son message, tel quel. */
    data class Refused(val reason: String) : ContributionOutcome
}
