package app.hexavore.domain.progress

import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.MacroGoalKind
import app.hexavore.domain.nutrition.MacroTotals

/**
 * Ce qu'une journée doit tenir pour être **parfaite**.
 *
 * Une fourchette asymétrique selon la stratégie : en perte, large en dessous et serrée
 * au-dessus ; en prise, l'inverse ; en maintien, serrée des deux côtés. Seuls les calories
 * et les protéines sont jugés ([JUDGED]). Une limite ne se rate que par le haut. Une
 * journée sans objectif n'est jamais parfaite : elle casse la série sans compter comme un
 * échec.
 */
object PerfectDay {
    /** Les compteurs jugés : un choix de politique, écrit ici. */
    val JUDGED: Set<Macro> = setOf(Macro.CALORIES, Macro.PROTEIN)

    /**
     * Cette journée est-elle parfaite ?
     *
     * @param goal l'objectif de ce jour-là, ou `null` (jamais parfaite).
     */
    fun of(totals: MacroTotals, goal: DailyGoal?, strategy: GoalStrategy): Boolean {
        if (goal == null) return false
        return JUDGED.all { macro -> within(totals[macro].value, goal[macro], macro, strategy) }
    }

    /** Cette valeur est-elle dans la fourchette ? Un objectif à zéro ne se juge pas. */
    fun within(value: Double, target: Double, macro: Macro, strategy: GoalStrategy): Boolean {
        if (target <= 0.0) return true

        val tolerance = Tolerance.of(strategy)
        val underCeiling = value <= target * (1 + tolerance.over)
        // Une limite n'a pas de plancher.
        val overFloor = macro.goal == MacroGoalKind.LIMIT || value >= target * (1 - tolerance.under)

        return underCeiling && overFloor
    }
}

/** De combien s'écarter, de quel côté, en fractions de l'objectif. */
data class Tolerance(
    /** Ce qu'on a le droit d'avoir en moins, pour une **cible**. */
    val under: Double,
    /** Ce qu'on a le droit d'avoir en plus. */
    val over: Double,
) {
    companion object {
        /**
         * La fourchette d'une stratégie. Sans `else` : une nouvelle stratégie doit dire de
         * quel côté elle penche.
         */
        fun of(strategy: GoalStrategy): Tolerance = when (strategy) {
            GoalStrategy.LOSE -> Tolerance(under = WIDE, over = TIGHT)
            GoalStrategy.MAINTAIN -> Tolerance(under = TIGHT, over = TIGHT)
            GoalStrategy.GAIN -> Tolerance(under = TIGHT, over = WIDE)
        }

        /** Le côté qui ne coûte rien : un quart de l'objectif. */
        private const val WIDE = 0.25

        /** Le côté qui coûte le résultat : un dixième. */
        private const val TIGHT = 0.10
    }
}
