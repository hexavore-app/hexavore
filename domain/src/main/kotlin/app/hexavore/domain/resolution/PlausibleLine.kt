package app.hexavore.domain.resolution

import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.NutrientValues

/**
 * Ce qu'une ligne ne peut pas être, et qui arrive pourtant : le prompt le dit, mais une
 * consigne se contourne. Rien n'est rejeté ni corrigé : la ligne reçoit le contour
 * pointillé de l'estimé, et l'utilisateur décide.
 */
object PlausibleLine {
    /**
     * En dessous de 5 g, un poids ne décrit plus une portion. Pas 1 g : une épice se pèse
     * ainsi. Les erreurs d'échelle (une pomme à 2 g) tombent bien en dessous.
     */
    const val MINIMUM_GRAMS = 5.0

    /**
     * Ce poids décrit-il une portion ? Zéro n'est pas suspect ici : il manque, et l'écran
     * le réclame.
     */
    fun suspiciousWeight(grams: Double): Boolean = grams > 0.0 && grams < MINIMUM_GRAMS

    /**
     * Six zéros prétendant être complets : aucun aliment estimé n'est ainsi (l'eau vient du
     * catalogue). `null` se voit comme un manque ; zéro se lirait comme une mesure.
     */
    fun emptyValues(values: NutrientValues): Boolean = Macro.entries.all { values[it] == 0.0 }
}
