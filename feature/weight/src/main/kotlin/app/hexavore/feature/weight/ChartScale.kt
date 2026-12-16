package app.hexavore.feature.weight

import app.hexavore.domain.profile.WeightAim
import app.hexavore.domain.usecase.TrendPoint
import app.hexavore.domain.usecase.WeightTrend
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * L'échelle du graphique, séparée du dessin pour se tester. La trajectoire est lue avec la
 * même règle que les points. Les fractions sont dans `[0, 1]`, [y][yOf] compté depuis le
 * bas.
 */
internal class ChartScale private constructor(
    private val from: LocalDate,
    private val to: LocalDate,
    private val low: Double,
    private val high: Double,
) {
    /** Où tombe cette date, de la gauche (0) à la droite (1). Débordements compris. */
    fun xOf(date: LocalDate): Float =
        (ChronoUnit.DAYS.between(from, date).toDouble() / ChronoUnit.DAYS.between(from, to)).toFloat()

    /** Où tombe ce poids, du bas (0) au haut (1). */
    fun yOf(weightKg: Double): Float = ((weightKg - low) / (high - low)).toFloat()

    /**
     * La pesée la plus proche de [fraction] en largeur, dans [points] triés par date : celle
     * qu'un doigt posé là désigne. À égale distance, la plus ancienne. `null` sans pesée.
     */
    fun nearest(points: List<TrendPoint>, fraction: Float): Int? =
        points.indices.minByOrNull { abs(xOf(points[it].date) - fraction) }

    /** Le poids le plus bas et le plus haut de l'échelle, tels que l'axe les affiche. */
    val bounds: ClosedFloatingPointRange<Double> get() = low..high

    /** La plage de dates couverte. */
    val span: ClosedRange<LocalDate> get() = from..to

    companion object {
        /** De l'air au-dessus et au-dessous des mesures, en fraction de leur amplitude. */
        private const val PADDING_FRACTION = 0.12

        /**
         * L'amplitude minimale de l'axe vertical : 300 g d'écart ne doivent pas remplir la
         * hauteur.
         */
        private const val MIN_RANGE_KG = 2.0

        /**
         * L'échelle d'une courbe, ou `null` sous deux pesées. L'axe des dates s'arrête aux
         * mesures, pas à l'échéance, qui tasserait la courbe.
         */
        fun of(trend: WeightTrend): ChartScale? {
            val span = trend.span() ?: return null
            val shown = trend.valuesOver(span)
            val low = shown.min()
            val high = shown.max()
            // La plus large des deux respirations.
            val padding = maxOf((high - low) * PADDING_FRACTION, (MIN_RANGE_KG - (high - low)) / 2)
            return ChartScale(
                from = span.start,
                to = span.endInclusive,
                low = low - padding,
                high = high + padding,
            )
        }

        /** De la première pesée à la dernière, ou `null` sous deux jours distincts. */
        private fun WeightTrend.span(): ClosedRange<LocalDate>? {
            val first = points.firstOrNull()?.date ?: return null
            return (first..points.last().date).takeIf { it.start != it.endInclusive }
        }

        /**
         * Ce que le graphique contient : les mesures, la tendance, et les bouts de la
         * trajectoire dans la fenêtre.
         */
        private fun WeightTrend.valuesOver(span: ClosedRange<LocalDate>): List<Double> =
            points.flatMap { listOf(it.weightKg, it.trendKg) } +
                aim?.let { listOf(it.weightAt(span.start), it.weightAt(span.endInclusive)) }.orEmpty()
    }
}

/**
 * Le poids que la trajectoire annonce ce jour-là ; la droite se prolonge au-delà de ses
 * bornes.
 */
internal fun WeightAim.weightAt(date: LocalDate): Double =
    fromKg + weeklySlope * ChronoUnit.DAYS.between(from, date) / DAYS_PER_WEEK

private const val DAYS_PER_WEEK = 7.0
