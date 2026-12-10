package app.hexavore.feature.weight

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.usecase.TrendPoint
import app.hexavore.domain.usecase.WeightTrend
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * La courbe : les pesées (fines), la tendance (en évidence), le cap annoncé (en
 * pointillés), et la légende qui les nomme. Dessinée à la main : trois polylignes ne
 * justifient pas une bibliothèque.
 */
@Composable
internal fun WeightChart(
    trend: WeightTrend,
    units: UnitSystem,
    trendShown: Boolean,
    onTrendShown: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale = remember(trend) { ChartScale.of(trend) } ?: return
    val ink = chartInk()
    val description = pluralStringResource(R.plurals.weight_chart_a11y, trend.points.size, trend.points.size)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(ChartHeight)
                // Le lecteur d'ecran recoit le nombre de mesures ; la liste porte les
                // chiffres.
                .clearAndSetSemantics { contentDescription = description },
        ) {
            trend.aim?.let { aim ->
                val fromKg = aim.weightAt(scale.span.start)
                val toKg = aim.weightAt(scale.span.endInclusive)
                drawAim(scale, fromKg, toKg, ink.aim)
            }
            // Les pesees sous la tendance.
            drawMeasureLine(scale, trend.points, ink.measure)
            if (trendShown) drawTrend(scale, trend.points, ink.trend)
            drawMeasures(scale, trend.points, ink.measure)
        }
        // `ChartScale.of` a deja refuse une courbe de moins de deux pesees.
        trend.axisEnds()?.let { (first, last) -> Axis(first, last, units) }
        ChartLegend(ink = ink, aimShown = trend.aim != null, trendShown = trendShown, onTrendShown = onTrendShown)
    }
}

/**
 * La première et la dernière pesée, ou `null`. Un [TrendPoint] porte sa date et son poids
 * ensemble.
 */
internal fun WeightTrend.axisEnds(): Pair<TrendPoint, TrendPoint>? = points.firstOrNull()?.let { it to points.last() }

/**
 * Les deux bouts de la courbe : deux vraies pesées, pas les bornes des axes (sur une courbe
 * qui descend, elles annonçaient une hausse). Écrits comme la liste : unités et ordre
 * jour/mois de la langue.
 */
@Composable
private fun Axis(first: TrendPoint, last: TrendPoint, units: UnitSystem) {
    val style = MaterialTheme.typography.labelSmall
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    // Le motif jour-mois de la langue.
    val dayMonth = remember(locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dM"), locale)
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label(dayMonth.format(first.date), first.weightKg, units), style = style, color = ink)
        Text(text = label(dayMonth.format(last.date), last.weightKg, units), style = style, color = ink)
    }
}

@Composable
private fun label(date: String, weightKg: Double, units: UnitSystem) =
    stringResource(R.string.weight_axis_label, date, weightLabel(weightKg, units))

private val ChartHeight = 160.dp

/** Le cap annoncé, en pointillés d'un bord à l'autre : c'est une droite. */
private fun DrawScope.drawAim(scale: ChartScale, fromKg: Double, toKg: Double, color: Color) {
    drawLine(
        color = color,
        start = Offset(0f, height(scale.yOf(fromKg))),
        end = Offset(size.width, height(scale.yOf(toKg))),
        strokeWidth = AimWidth.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(AIM_DASH, AIM_GAP)),
    )
}

/** La tendance, d'un bout à l'autre. */
private fun DrawScope.drawTrend(scale: ChartScale, points: List<TrendPoint>, color: Color) {
    points.zipWithNext { previous, next ->
        drawLine(
            color = color,
            start = Offset(size.width * scale.xOf(previous.date), height(scale.yOf(previous.trendKg))),
            end = Offset(size.width * scale.xOf(next.date), height(scale.yOf(next.trendKg))),
            strokeWidth = TrendWidth.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/** Les pesées reliées, fines et estompées. */
private fun DrawScope.drawMeasureLine(scale: ChartScale, points: List<TrendPoint>, color: Color) {
    points.zipWithNext { previous, next ->
        drawLine(
            color = color.copy(alpha = MEASURE_LINE_ALPHA),
            start = Offset(size.width * scale.xOf(previous.date), height(scale.yOf(previous.weightKg))),
            end = Offset(size.width * scale.xOf(next.date), height(scale.yOf(next.weightKg))),
            strokeWidth = MeasureLineWidth.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/** Les mesures, discrètes : des points, posés sur leur trait. */
private fun DrawScope.drawMeasures(scale: ChartScale, points: List<TrendPoint>, color: Color) {
    points.forEach { point ->
        drawCircle(
            color = color,
            radius = MeasureRadius.toPx(),
            center = Offset(size.width * scale.xOf(point.date), height(scale.yOf(point.weightKg))),
        )
    }
}

/** La hauteur en pixels d'une fraction comptée depuis le bas. */
private fun Size.height(fraction: Float): Float = height * (1f - fraction)

private fun DrawScope.height(fraction: Float): Float = size.height(fraction)
