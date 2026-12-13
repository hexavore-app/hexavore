package app.hexavore.domain.usecase

import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.goal.EnergyExpenditureCalculator
import app.hexavore.domain.goal.GoalGuard
import app.hexavore.domain.goal.GoalSafetyPolicy
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.goal.KCAL_PER_KILOGRAM
import app.hexavore.domain.goal.MacroDistributionPolicy
import app.hexavore.domain.profile.UserProfile
import app.hexavore.domain.time.Clock
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** Ce que l'utilisateur vise. [targetWeightKg] et [targetDate] sont nuls en maintien. */
data class GoalRequest(
    val strategy: GoalStrategy,
    val currentWeightKg: Double,
    val targetWeightKg: Double? = null,
    val targetDate: LocalDate? = null,
)

/**
 * Le résultat complet : l'objectif, et de quoi l'expliquer (TDEE, garde-fous qui ont mordu,
 * date atteignable), pour que l'écran ne refasse pas le calcul.
 */
data class GoalPlan(
    val goal: DailyGoal,
    val tdee: Double,
    val guardsApplied: Set<GoalGuard>,
    val reachableOn: LocalDate?,
    val carbsBelowMinimum: Boolean,
    /**
     * Le plancher qui a retenu tout le déficit, ou `null`. Sans lui, l'écran afficherait
     * « 0 kg par semaine » sous « Perdre du poids » sans dire pourquoi.
     */
    val withholdingFloorKcal: Double? = null,
) {
    val capped: Boolean get() = guardsApplied.isNotEmpty()

    /**
     * La date choisie précède celle qu'un rythme sain permet : les objectifs suivent le
     * rythme sain, et la date ne sera pas tenue. L'écran ne l'accepte qu'avec une
     * confirmation explicite.
     */
    fun outpaces(targetDate: LocalDate?): Boolean {
        val reachable = reachableOn ?: return false
        return targetDate != null && targetDate < reachable
    }

    /**
     * L'écart entre la somme des macros et les calories, en kcal. Quelques kcal d'arrondi :
     * les calories font foi. Exposé pour être vérifié par les tests.
     */
    val energyGap: Double get() = goal.macroEnergy - goal.kcal

    /**
     * Le rythme produit, en kg par semaine (négatif en perte), après garde-fous : c'est
     * l'aperçu affiché sous les échéances.
     */
    val weeklyWeightChangeKg: Double
        get() = (goal.kcal - tdee) * DAYS_PER_WEEK / KCAL_PER_KILOGRAM
}

private const val DAYS_PER_WEEK = 7.0

/**
 * Le calcul d'un objectif, de bout en bout :
 *
 * ```
 * BMR → TDEE → Δkcal demandé par l'échéance → garde-fous → répartition
 * ```
 *
 * Chaque étape se teste seule ; celui-ci les enchaîne. L'horloge est injectée : l'âge et
 * les jours restants en dépendent.
 */
class CalculateDailyGoal(private val clock: Clock) {
    operator fun invoke(profile: UserProfile, request: GoalRequest): GoalPlan {
        val today = clock.today()
        val tdee = EnergyExpenditureCalculator.totalExpenditure(profile, request.currentWeightKg, today)

        val budget = GoalSafetyPolicy.apply(
            rawDeltaKcal = request.rawDailyDelta(today),
            tdee = tdee,
            currentWeightKg = request.currentWeightKg,
            targetWeightKg = request.targetWeightKg,
            sex = profile.sex,
            from = today,
        )

        // L'objectif est arrondi avant la repartition, pour retomber sur le chiffre
        // affiche.
        val kcal = (tdee + budget.dailyDeltaKcal).roundToInt().toDouble()
        val macros = MacroDistributionPolicy.distribute(
            kcal = kcal,
            strategy = request.strategy,
            currentWeightKg = request.currentWeightKg,
            targetWeightKg = request.targetWeightKg ?: request.currentWeightKg,
        )

        return GoalPlan(
            goal = macros.goal,
            tdee = tdee,
            guardsApplied = budget.guardsApplied,
            reachableOn = budget.reachableOn,
            carbsBelowMinimum = macros.carbsBelowMinimum,
            withholdingFloorKcal = budget.withholdingFloorKcal,
        )
    }

    /**
     * Ce que l'échéance demanderait, sans limite. Zéro en maintien, si l'échéance est
     * passée, ou si le poids visé est du mauvais côté de la stratégie (l'écran refuse ce
     * poids ; ceci est le filet).
     */
    private fun GoalRequest.rawDailyDelta(today: LocalDate): Double {
        val target = targetWeightKg
        val date = targetDate
        if (target == null || date == null) return 0.0

        val days = ChronoUnit.DAYS.between(today, date)
        val delta = if (days > 0) (target - currentWeightKg) * KCAL_PER_KILOGRAM / days else 0.0
        return if (strategy.heads(delta)) delta else 0.0
    }
}

/** Un écart dans le sens de la stratégie : négatif pour perdre, positif pour prendre, aucun pour maintenir. */
private fun GoalStrategy.heads(deltaKcal: Double): Boolean = when (this) {
    GoalStrategy.LOSE -> deltaKcal < 0
    GoalStrategy.GAIN -> deltaKcal > 0
    GoalStrategy.MAINTAIN -> false
}
