package app.hexavore.domain.nutrition

/**
 * Les six compteurs, vocabulaire commun de toutes les couches. Chacun porte ce qu'on
 * cherche à en faire (l'atteindre ou ne pas le dépasser) : une jauge de sucres ne se lit
 * pas comme une jauge de protéines. [CALORIES] est traité comme les cinq autres.
 */
enum class Macro(val goal: MacroGoalKind) {
    /** Mesure principale. Les calories font foi, les macros sont des répartitions. */
    CALORIES(MacroGoalKind.TARGET),

    /** Le besoin le plus contraint : c'est lui qui préserve la masse maigre. */
    PROTEIN(MacroGoalKind.TARGET),

    /** Le solde du budget énergétique. Une limite : les dépasser fait déborder les calories. */
    CARBS(MacroGoalKind.LIMIT),

    /**
     * Sous-ensemble des glucides, plafonné à 10 % des calories (OMS). Sa jauge ne s'allume
     * qu'au dépassement.
     */
    SUGARS(MacroGoalKind.LIMIT),

    /** Limite. Le plancher physiologique est garanti par le calcul de l'objectif. */
    FAT(MacroGoalKind.LIMIT),

    /** Objectif à atteindre : 14 g pour 1 000 kcal, plancher 25 g. */
    FIBER(MacroGoalKind.TARGET),
}
