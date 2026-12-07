package app.hexavore.domain.nutrition

/**
 * Le cumul d'une macro et sa fiabilité. [complete] est `false` dès qu'une ligne avait une
 * valeur inconnue : le total est minoré, et l'interface le dit.
 */
data class MacroTotal(val value: Double, val complete: Boolean)

data class MacroTotals(
    val calories: MacroTotal,
    val protein: MacroTotal,
    val carbs: MacroTotal,
    val sugars: MacroTotal,
    val fat: MacroTotal,
    val fiber: MacroTotal,
) {
    /** Accès par macro. Même forme que la palette du design system, à dessein. */
    operator fun get(macro: Macro): MacroTotal = when (macro) {
        Macro.CALORIES -> calories
        Macro.PROTEIN -> protein
        Macro.CARBS -> carbs
        Macro.SUGARS -> sugars
        Macro.FAT -> fat
        Macro.FIBER -> fiber
    }

    companion object {
        /** Aucune ligne : tout à zéro, et complet — zéro connu n'est pas zéro ignoré. */
        val Empty: MacroTotals = of(emptyList())

        /**
         * Cumule des lignes en retenant les incomplètes. Une liste vide donne des totaux
         * complets à zéro.
         */
        fun of(entries: List<Macros>): MacroTotals {
            fun total(macro: Macro) = MacroTotal(
                value = entries.sumOf { it[macro] ?: 0.0 },
                complete = entries.all { it[macro] != null },
            )

            return MacroTotals(
                calories = total(Macro.CALORIES),
                protein = total(Macro.PROTEIN),
                carbs = total(Macro.CARBS),
                sugars = total(Macro.SUGARS),
                fat = total(Macro.FAT),
                fiber = total(Macro.FIBER),
            )
        }
    }
}
