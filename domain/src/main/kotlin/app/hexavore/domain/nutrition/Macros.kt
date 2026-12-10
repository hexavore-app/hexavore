package app.hexavore.domain.nutrition

/**
 * Les valeurs nutritionnelles d'une ligne de journal. `null` veut dire **inconnu**, jamais
 * zéro : additionner des inconnus comme des zéros fausserait le journal en silence.
 * L'énergie est toujours connue.
 */
data class Macros(
    val kcal: Double,
    val protein: Double?,
    val carbs: Double?,
    val sugars: Double?,
    val fat: Double?,
    val fiber: Double?,
) {
    /** Accès par macro, pour parcourir les six sans les énumérer à la main. */
    operator fun get(macro: Macro): Double? = when (macro) {
        Macro.CALORIES -> kcal
        Macro.PROTEIN -> protein
        Macro.CARBS -> carbs
        Macro.SUGARS -> sugars
        Macro.FAT -> fat
        Macro.FIBER -> fiber
    }

    companion object {
        /** Une ligne dont on ne connaît que l'énergie. Le cas d'un produit mal renseigné. */
        fun caloriesOnly(kcal: Double): Macros =
            Macros(kcal = kcal, protein = null, carbs = null, sugars = null, fat = null, fiber = null)
    }
}
