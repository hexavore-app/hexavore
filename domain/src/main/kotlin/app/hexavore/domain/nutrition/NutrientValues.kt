package app.hexavore.domain.nutrition

/**
 * Six teneurs dont **aucune** n'est obligatoire, énergie comprise : 143 aliments CIQUAL
 * n'ont pas d'énergie (feta, câpres), et leurs autres valeurs doivent survivre. `null` veut
 * dire inconnu, et le reste à travers toutes les opérations.
 */
data class NutrientValues(
    val kcal: Double? = null,
    val protein: Double? = null,
    val carbs: Double? = null,
    val sugars: Double? = null,
    val fat: Double? = null,
    val fiber: Double? = null,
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

    /** Remplace une valeur, les cinq autres inchangées. */
    fun with(macro: Macro, value: Double?): NutrientValues = when (macro) {
        Macro.CALORIES -> copy(kcal = value)
        Macro.PROTEIN -> copy(protein = value)
        Macro.CARBS -> copy(carbs = value)
        Macro.SUGARS -> copy(sugars = value)
        Macro.FAT -> copy(fat = value)
        Macro.FIBER -> copy(fiber = value)
    }

    /** `true` quand rien n'est renseigné — le cas d'une ligne qu'on vient d'ajouter. */
    val empty: Boolean get() = Macro.entries.all { this[it] == null }

    /**
     * Ce que [grams] grammes apportent, pour des valeurs données pour 100 g. Une valeur
     * inconnue le reste.
     */
    fun per(grams: Double): NutrientValues {
        val factor = grams / REFERENCE_GRAMS
        return NutrientValues(
            kcal = kcal?.times(factor),
            protein = protein?.times(factor),
            carbs = carbs?.times(factor),
            sugars = sugars?.times(factor),
            fat = fat?.times(factor),
            fiber = fiber?.times(factor),
        )
    }

    /** Ces valeurs comme ligne de journal, ou `null` si l'énergie manque. */
    fun toMacros(): Macros? = kcal?.let {
        Macros(kcal = it, protein = protein, carbs = carbs, sugars = sugars, fat = fat, fiber = fiber)
    }

    companion object {
        /** Les teneurs d'une fiche sont données pour cette masse. */
        const val REFERENCE_GRAMS = 100.0

        /** Le chemin inverse : ce qu'une ligne déjà enregistrée porte. */
        fun of(macros: Macros): NutrientValues = NutrientValues(
            kcal = macros.kcal,
            protein = macros.protein,
            carbs = macros.carbs,
            sugars = macros.sugars,
            fat = macros.fat,
            fiber = macros.fiber,
        )
    }
}
