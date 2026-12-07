package app.hexavore.domain.goal

import app.hexavore.domain.profile.UserProfile
import java.time.LocalDate

/**
 * Le métabolisme de base et la dépense totale, par **Mifflin-St Jeor** (la référence pour
 * la population générale, sans taux de masse grasse).
 *
 * ```
 * BMR  = 10 × poids(kg) + 6,25 × taille(cm) − 5 × âge + constante du sexe
 * TDEE = BMR × facteur d'activité
 * ```
 *
 * Marge d'erreur de ±10 % : c'est un point de départ, que l'adaptation hebdomadaire
 * corrige.
 */
object EnergyExpenditureCalculator {
    /** Le métabolisme de base, en kcal par jour. */
    fun basalRate(profile: UserProfile, weightKg: Double, on: LocalDate): Double = WEIGHT_FACTOR * weightKg +
        HEIGHT_FACTOR * profile.heightCm -
        AGE_FACTOR * profile.ageOn(on) +
        profile.sex.bmrConstant

    /** La dépense énergétique totale, exercice compris. */
    fun totalExpenditure(profile: UserProfile, weightKg: Double, on: LocalDate): Double =
        basalRate(profile, weightKg, on) * profile.activity.factor

    private const val WEIGHT_FACTOR = 10.0
    private const val HEIGHT_FACTOR = 6.25
    private const val AGE_FACTOR = 5.0
}
