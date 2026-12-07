package app.hexavore.domain.goal

import app.hexavore.domain.nutrition.KCAL_PER_GRAM_CARB
import app.hexavore.domain.nutrition.KCAL_PER_GRAM_FAT
import app.hexavore.domain.nutrition.KCAL_PER_GRAM_FIBER
import app.hexavore.domain.nutrition.KCAL_PER_GRAM_PROTEIN
import app.hexavore.domain.nutrition.Macro

/** Les six objectifs d'une journée : trois cibles et trois limites, selon [Macro]. */
data class DailyGoal(
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val sugars: Double,
    val fat: Double,
    val fiber: Double,
) {
    operator fun get(macro: Macro): Double = when (macro) {
        Macro.CALORIES -> kcal
        Macro.PROTEIN -> protein
        Macro.CARBS -> carbs
        Macro.SUGARS -> sugars
        Macro.FAT -> fat
        Macro.FIBER -> fiber
    }

    /**
     * Remplace un compteur, pour un objectif **manuel** saisi compteur par compteur. Un
     * objectif calculé ne se retouche pas ainsi.
     */
    fun with(macro: Macro, value: Double): DailyGoal = when (macro) {
        Macro.CALORIES -> copy(kcal = value)
        Macro.PROTEIN -> copy(protein = value)
        Macro.CARBS -> copy(carbs = value)
        Macro.SUGARS -> copy(sugars = value)
        Macro.FAT -> copy(fat = value)
        Macro.FIBER -> copy(fiber = value)
    }

    /**
     * L'énergie des quatre macros énergétiques, en kcal. Sans les sucres, déjà inclus dans
     * les glucides.
     */
    val macroEnergy: Double
        get() = KCAL_PER_GRAM_PROTEIN * protein +
            KCAL_PER_GRAM_FAT * fat +
            KCAL_PER_GRAM_FIBER * fiber +
            KCAL_PER_GRAM_CARB * carbs
}
