package app.hexavore.domain.goal

import app.hexavore.domain.profile.BodyBounds

/**
 * Ce qui ne va pas dans un poids visé. Chaque cas porte ses chiffres (« vise au moins 57
 * kg »).
 */
sealed interface TargetProblem {
    /** Perdre, vers un poids qui n'est pas plus bas que l'actuel. */
    data class NotBelowCurrent(val currentKg: Double) : TargetProblem

    /** Prendre, vers un poids qui n'est pas plus haut que l'actuel. */
    data class NotAboveCurrent(val currentKg: Double) : TargetProblem

    /** Une perte qui mènerait sous un IMC de 18,5 : la maigreur. */
    data class BelowLean(val heightCm: Double, val leanKg: Double) : TargetProblem

    /** Une prise au-delà de ce que ce corps peut peser. */
    data class AboveRange(val heightCm: Double, val maxKg: Double) : TargetProblem

    /** Déjà au seuil de la maigreur : rien à perdre, quel que soit le poids tapé. */
    data class NoRoomToLose(val heightCm: Double, val leanKg: Double) : TargetProblem
}

/**
 * Ce que ce poids visé a de faux pour cette stratégie, ou `null`.
 *
 * Le poids doit suivre le sens de la stratégie, et une perte s'arrête à un IMC de 18,5. Un
 * poids visé absent ou un profil invraisemblable ne sont pas jugés ici.
 */
fun checkTarget(strategy: GoalStrategy, heightCm: Double, currentKg: Double, targetKg: Double?): TargetProblem? {
    if (heightCm !in BodyBounds.HEIGHTS_CM || currentKg !in BodyBounds.weightsFor(heightCm)) return null

    return when (strategy) {
        GoalStrategy.MAINTAIN -> null
        GoalStrategy.LOSE -> lossProblem(heightCm, currentKg, targetKg)
        GoalStrategy.GAIN -> gainProblem(heightCm, currentKg, targetKg)
    }
}

private fun lossProblem(heightCm: Double, currentKg: Double, targetKg: Double?): TargetProblem? {
    val leanKg = BodyBounds.leanWeightFor(heightCm)
    return when {
        currentKg <= leanKg -> TargetProblem.NoRoomToLose(heightCm, leanKg)
        targetKg == null -> null
        targetKg >= currentKg -> TargetProblem.NotBelowCurrent(currentKg)
        targetKg < leanKg -> TargetProblem.BelowLean(heightCm, leanKg)
        else -> null
    }
}

private fun gainProblem(heightCm: Double, currentKg: Double, targetKg: Double?): TargetProblem? {
    val heaviestKg = BodyBounds.weightsFor(heightCm).endInclusive
    return when {
        targetKg == null -> null
        targetKg <= currentKg -> TargetProblem.NotAboveCurrent(currentKg)
        targetKg > heaviestKg -> TargetProblem.AboveRange(heightCm, heaviestKg)
        else -> null
    }
}
