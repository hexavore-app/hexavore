package app.hexavore.domain.profile

import app.hexavore.domain.goal.Goal
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.pow

/** Les sept jours de la fenêtre de lissage. */
const val TREND_WINDOW_DAYS = 7

/**
 * Trois pesées par fenêtre, sans quoi une moyenne de sept jours n'est qu'une pesée : pas de
 * pente, pas de suggestion. Un silence vaut mieux qu'un conseil fondé sur une pesée.
 */
const val MIN_WEIGHINGS_PER_WINDOW = 3

/**
 * La moyenne mobile sur les sept jours **qui finissent ce jour-là** (le passé ne dépend pas
 * de l'avenir). `null` sous [MIN_WEIGHINGS_PER_WINDOW] pesées.
 */
fun List<WeightEntry>.movingAverageOn(day: LocalDate): Double? {
    val floor = day.minusDays(TREND_WINDOW_DAYS - 1L)
    val window = filter { !it.date.isBefore(floor) && !it.date.isAfter(day) }
    return if (window.size < MIN_WEIGHINGS_PER_WINDOW) null else window.sumOf { it.weightKg } / window.size
}

/**
 * Un dixième du chemin par jour écoulé, la valeur de *The Hacker's Diet* : efface l'eau et
 * le sel, laisse voir une vraie perte en une semaine.
 */
const val TREND_DAILY_SMOOTHING = 0.10

/**
 * La tendance au jour de chaque pesée : une moyenne qui oublie à proportion du temps écoulé
 * (`1 − 0,9^jours`). Elle existe dès la première pesée, même espacées, au contraire de la
 * moyenne sur sept jours qui se trace par fragments.
 *
 * La pente de l'adaptation hebdomadaire garde sa règle ([weeklySlopeOn]) : un conseil doit
 * se taire sur peu de données, une courbe montre ce qu'il y a.
 *
 * @return une valeur par date de pesée.
 */
fun List<WeightEntry>.trendByDate(): Map<LocalDate, Double> {
    val trends = LinkedHashMap<LocalDate, Double>()
    var previous: WeightEntry? = null
    var trend = 0.0

    sortedBy { it.date }.forEach { entry ->
        trend = previous?.let { before ->
            // Au moins un jour, pour que deux pesees le meme jour comptent.
            val days = ChronoUnit.DAYS.between(before.date, entry.date).coerceAtLeast(1)
            val step = 1.0 - (1.0 - TREND_DAILY_SMOOTHING).pow(days.toDouble())
            trend + step * (entry.weightKg - trend)
        } ?: entry.weightKg
        trends[entry.date] = trend
        previous = entry
    }
    return trends
}

/**
 * La pente en kg par semaine : deux moyennes espacées de sept jours, plutôt qu'une
 * régression, pour qu'elle s'explique en une phrase. `null` si l'une des fenêtres est trop
 * pauvre.
 */
fun List<WeightEntry>.weeklySlopeOn(day: LocalDate): Double? {
    val now = movingAverageOn(day)
    val before = movingAverageOn(day.minusDays(TREND_WINDOW_DAYS.toLong()))
    return if (now == null || before == null) null else now - before
}

/**
 * La trajectoire annoncée, tracée en pointillés ; l'adaptation compare la pente réelle à la
 * sienne.
 */
data class WeightAim(val from: LocalDate, val fromKg: Double, val to: LocalDate, val toKg: Double) {
    /**
     * Le rythme annoncé, en kg par semaine (négatif pour une perte). Il ne bouge pas quand
     * on prend du retard : le recalculer durcirait la cible et ferait osciller l'objectif.
     */
    val weeklySlope: Double
        get() = (toKg - fromKg) / ChronoUnit.DAYS.between(from, to) * TREND_WINDOW_DAYS
}

/**
 * La trajectoire de cet objectif, depuis la dernière pesée connue à son début : elle reste
 * immobile pendant qu'on avance. `null` sans poids visé, sans échéance après le début, ou
 * sans pesée antérieure.
 */
fun Goal.declaredAim(weights: List<WeightEntry>): WeightAim? {
    val toKg = targetWeightKg
    val to = targetDate?.takeIf { it.isAfter(startedAt) }
    val fromKg = weights.weightKnownOn(startedAt)
    return if (toKg == null || to == null || fromKg == null) {
        null
    } else {
        WeightAim(from = startedAt, fromKg = fromKg, to = to, toKg = toKg)
    }
}

/** La dernière pesée qui ne suit pas [date], ou `null`. */
private fun List<WeightEntry>.weightKnownOn(date: LocalDate): Double? =
    filter { !it.date.isAfter(date) }.maxByOrNull { it.date }?.weightKg
