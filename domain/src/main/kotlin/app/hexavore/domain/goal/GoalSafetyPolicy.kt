package app.hexavore.domain.goal

import app.hexavore.domain.profile.Sex
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToLong

/**
 * L'énergie d'un kilo de tissu adipeux. Approximation linéaire, d'où l'adaptation
 * hebdomadaire.
 */
const val KCAL_PER_KILOGRAM = 7_700.0

private const val DAYS_PER_WEEK = 7.0

/** Ce qu'un garde-fou a retenu, et lequel a mordu. */
enum class GoalGuard {
    /** Perte ≤ 1 % du poids par semaine, prise ≤ 0,5 %. */
    SPEED,

    /** |Δkcal| ≤ 25 % du TDEE. */
    DEVIATION,

    /**
     * 1 200 kcal (femme) · 1 500 (homme) · 1 350 (non précisé). Il retient un déficit, ne
     * crée jamais de surplus.
     */
    FLOOR,

    /** Prise ≤ +20 % du TDEE. */
    GAIN_CEILING,
}

/**
 * Le résultat des garde-fous.
 *
 * [reachableOn] : la date atteignable au rythme retenu, quand un garde-fou a mordu et
 * qu'une date était visée ; l'écran la propose. [withholdingFloorKcal] : le plancher, quand
 * il a retenu tout le déficit (aucune date ne l'atteint) ; `null` sinon.
 */
data class SafeEnergyBudget(
    val dailyDeltaKcal: Double,
    val guardsApplied: Set<GoalGuard>,
    val reachableOn: LocalDate?,
    val withholdingFloorKcal: Double? = null,
) {
    val capped: Boolean get() = guardsApplied.isNotEmpty()
}

/**
 * Les quatre garde-fous, dans l'ordre. Chacun peut réduire l'ambition, jamais l'augmenter
 * (testé). L'application ne refuse jamais : elle propose la date atteignable.
 */
object GoalSafetyPolicy {
    /**
     * Le déficit ou surplus quotidien, ramené à ce qui est sûr.
     *
     * @param rawDeltaKcal ce que l'échéance demanderait, sans limite.
     * @param tdee la dépense totale, qui sert de référence aux bornes relatives.
     * @param currentWeightKg le poids **actuel** : la vitesse est un pourcentage de lui.
     * @param targetWeightKg le poids visé, pour recalculer la date atteignable.
     */
    @Suppress("LongParameterList")
    fun apply(
        rawDeltaKcal: Double,
        tdee: Double,
        currentWeightKg: Double,
        targetWeightKg: Double?,
        sex: Sex,
        from: LocalDate,
    ): SafeEnergyBudget {
        val guards = mutableSetOf<GoalGuard>()
        var delta = rawDeltaKcal

        delta = delta.cappedBySpeed(currentWeightKg, guards)
        delta = delta.cappedByDeviation(tdee, guards)
        delta = delta.cappedByGainCeiling(tdee, guards)
        delta = delta.cappedByFloor(tdee, sex, guards)

        return SafeEnergyBudget(
            dailyDeltaKcal = delta,
            guardsApplied = guards,
            reachableOn = reachableDate(guards, delta, currentWeightKg, targetWeightKg, from),
            withholdingFloorKcal = sex.kcalFloor.takeIf { GoalGuard.FLOOR in guards && delta == 0.0 },
        )
    }

    /** Vitesse maximale : 1 % du poids par semaine en perte, 0,5 % en prise. */
    private fun Double.cappedBySpeed(currentWeightKg: Double, guards: MutableSet<GoalGuard>): Double {
        val maxKgPerWeek = currentWeightKg * if (this < 0) MAX_LOSS_RATIO else MAX_GAIN_RATIO
        val limit = maxKgPerWeek * KCAL_PER_KILOGRAM / DAYS_PER_WEEK
        return coerceInto(-limit, limit, GoalGuard.SPEED, guards)
    }

    /** Écart maximal au TDEE : 25 %, dans les deux sens. */
    private fun Double.cappedByDeviation(tdee: Double, guards: MutableSet<GoalGuard>): Double {
        val limit = tdee * MAX_DEVIATION_RATIO
        return coerceInto(-limit, limit, GoalGuard.DEVIATION, guards)
    }

    /** Plafond de prise : +20 % du TDEE. Au-delà, le surplus part majoritairement en gras. */
    private fun Double.cappedByGainCeiling(tdee: Double, guards: MutableSet<GoalGuard>): Double =
        coerceInto(Double.NEGATIVE_INFINITY, tdee * MAX_GAIN_CEILING_RATIO, GoalGuard.GAIN_CEILING, guards)

    /**
     * Plancher absolu en calories, **pour un déficit seulement**. Si la dépense est déjà
     * dessous, la borne tombe à zéro : remonter au plancher ferait d'une perte une prise.
     */
    private fun Double.cappedByFloor(tdee: Double, sex: Sex, guards: MutableSet<GoalGuard>): Double =
        coerceInto(minOf(sex.kcalFloor - tdee, 0.0), Double.POSITIVE_INFINITY, GoalGuard.FLOOR, guards)

    /**
     * Borne, et note **qui** a borné. Le drapeau vient de la comparaison, pas d'un `!=` sur
     * des flottants.
     */
    private fun Double.coerceInto(
        minimum: Double,
        maximum: Double,
        guard: GoalGuard,
        guards: MutableSet<GoalGuard>,
    ): Double = when {
        this < minimum -> minimum.also { guards += guard }
        this > maximum -> maximum.also { guards += guard }
        else -> this
    }

    /**
     * La date à laquelle le poids cible est atteint au rythme retenu, arrondie au jour
     * supérieur. `null` si rien n'a été borné ou sans poids cible.
     */
    private fun reachableDate(
        guards: Set<GoalGuard>,
        delta: Double,
        currentWeightKg: Double,
        targetWeightKg: Double?,
        from: LocalDate,
    ): LocalDate? {
        val remainingKg = targetWeightKg?.let { abs(it - currentWeightKg) } ?: 0.0
        val computable = guards.isNotEmpty() && remainingKg > 0.0 && delta != 0.0

        return if (computable) {
            from.plusDays(ceil(remainingKg * KCAL_PER_KILOGRAM / abs(delta)).roundToLong())
        } else {
            null
        }
    }

    private val Sex.kcalFloor: Double
        get() = when (this) {
            Sex.MALE -> MALE_FLOOR
            Sex.FEMALE -> FEMALE_FLOOR
            Sex.UNSPECIFIED -> (MALE_FLOOR + FEMALE_FLOOR) / 2
        }

    private const val MAX_LOSS_RATIO = 0.01
    private const val MAX_GAIN_RATIO = 0.005
    private const val MAX_DEVIATION_RATIO = 0.25
    private const val MAX_GAIN_CEILING_RATIO = 0.20

    private const val MALE_FLOOR = 1_500.0
    private const val FEMALE_FLOOR = 1_200.0
}
