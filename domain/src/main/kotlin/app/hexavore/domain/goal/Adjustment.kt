package app.hexavore.domain.goal

import app.hexavore.domain.profile.TREND_WINDOW_DAYS
import app.hexavore.domain.profile.WeightEntry
import app.hexavore.domain.profile.weeklySlopeOn
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/** L'écart hebdomadaire au-delà duquel corriger. En deçà, c'est du bruit. */
const val SIGNIFICANT_GAP_KG_PER_WEEK = 0.15

/** La correction maximale d'un ajustement, en kcal par jour : au-delà, l'objectif oscille. */
const val MAX_ADJUSTMENT_KCAL = 150.0

/** La fenêtre sur laquelle l'adhérence se mesure. */
const val ADHERENCE_WINDOW_DAYS = 14

/**
 * Les jours notés requis sur la fenêtre (70 %) : sur un journal troué, on ne saurait pas si
 * l'écart vient du corps ou de la saisie.
 */
const val MIN_DAYS_WITH_ENTRY = 10

/** Le silence après une réponse — acceptée ou ignorée. Deux semaines. */
const val QUIET_DAYS_AFTER_RESPONSE = 14

private const val DAYS_PER_WEEK = 7.0

/**
 * L'écart **persistant** entre rythme visé et réel, en kg par semaine (`visée − réelle`,
 * positif si on va moins vite).
 *
 * Deux semaines de suite et dans le même sens ; une oscillation ne se corrige pas. `null`
 * si une pente manque (moins de trois pesées) ou si l'écart n'est pas significatif deux
 * fois.
 */
fun List<WeightEntry>.persistentGap(aimedWeeklyKg: Double, on: LocalDate): Double? {
    val now = gapOn(aimedWeeklyKg, on)
    val before = gapOn(aimedWeeklyKg, on.minusDays(TREND_WINDOW_DAYS.toLong()))
    return now?.takeIf { before != null && it.persistsFrom(before) }
}

private fun List<WeightEntry>.gapOn(aimed: Double, on: LocalDate) = weeklySlopeOn(on)?.let { aimed - it }

private fun Double.persistsFrom(before: Double) = significant() && before.significant() && sameSignAs(before)

private fun Double.significant(): Boolean = abs(this) > SIGNIFICANT_GAP_KG_PER_WEEK

/** Deux écarts de signes opposés sont une oscillation, pas une persistance. */
private fun Double.sameSignAs(other: Double): Boolean = (this > 0) == (other > 0)

/**
 * `true` si au moins [MIN_DAYS_WITH_ENTRY] des [ADHERENCE_WINDOW_DAYS] derniers jours
 * portent une saisie. Compte les jours, pas les plats.
 */
fun Set<LocalDate>.adherentOn(day: LocalDate): Boolean {
    val floor = day.minusDays(ADHERENCE_WINDOW_DAYS - 1L)
    return count { !it.isBefore(floor) && !it.isAfter(day) } >= MIN_DAYS_WITH_ENTRY
}

/** La correction en kcal par jour, `écart × 7700 / 7`, bornée à ±[MAX_ADJUSTMENT_KCAL]. */
fun correctionKcal(gapKgPerWeek: Double): Double =
    (gapKgPerWeek * KCAL_PER_KILOGRAM / DAYS_PER_WEEK).coerceIn(-MAX_ADJUSTMENT_KCAL, MAX_ADJUSTMENT_KCAL)

/**
 * Une correction proposée, jamais appliquée seule. [proposed] est l'objectif complet tel
 * qu'il serait écrit, garde-fous passés : accepter donne exactement ce que la carte
 * annonce.
 */
data class AdjustmentSuggestion(
    val actualWeeklyKg: Double,
    val aimedWeeklyKg: Double,
    val current: DailyGoal,
    val proposed: DailyGoal,
) {
    /**
     * Ce que la carte annonce : la correction **retenue**, parfois plus petite que l'écart,
     * car les garde-fous ont le dernier mot.
     */
    val deltaKcal: Int get() = (proposed.kcal - current.kcal).roundToInt()
}
