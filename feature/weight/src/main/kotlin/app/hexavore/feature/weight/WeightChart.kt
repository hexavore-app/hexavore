package app.hexavore.feature.weight

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.component.rememberHaptics
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.usecase.TrendPoint
import app.hexavore.domain.usecase.WeightTrend
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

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
    val points = trend.points
    // Une pesee ajoutee ou retiree deplace les autres : la selection repart de zero.
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    var chart by remember { mutableStateOf(IntSize.Zero) }
    val haptics = rememberHaptics()
    val labels = points.map { pointLabel(it, units, trendShown) }
    val pointer = MaterialTheme.colorScheme.onSurface

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(ChartHeight)
                .onSizeChanged { chart = it }
                .scrubbing(
                    key = points,
                    nearest = { scale.nearest(points, it) },
                    selected = { selected },
                    onSelect = { selected = it },
                    haptics = haptics,
                ),
        ) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    // Le nombre de mesures ; chaque pesee est ensuite un element.
                    .clearAndSetSemantics { contentDescription = description },
            ) {
                trend.aim?.let { aim ->
                    val fromKg = aim.weightAt(scale.span.start)
                    val toKg = aim.weightAt(scale.span.endInclusive)
                    drawAim(scale, fromKg, toKg, ink.aim)
                }
                // Les pesees sous la tendance.
                drawMeasureLine(scale, points, ink.measure)
                if (trendShown) drawTrend(scale, points, ink.trend)
                drawMeasures(scale, points, ink.measure)
                selected?.let { drawSelection(scale, points[it], pointer) }
            }
            PointTargets(
                points = points,
                position = { point ->
                    IntOffset(
                        (chart.width * scale.xOf(point.date)).roundToInt(),
                        (chart.height * (1f - scale.yOf(point.weightKg))).roundToInt(),
                    )
                },
                labels = labels.map { it.spoken },
                modifier = Modifier.matchParentSize(),
            )
            SelectedBubble(selected = { selected }, points = points, labels = labels, scale = scale)
        }
        // `ChartScale.of` a deja refuse une courbe de moins de deux pesees.
        trend.axisEnds()?.let { (first, last) -> Axis(first, last, units) }
        ChartLegend(ink = ink, aimShown = trend.aim != null, trendShown = trendShown, onTrendShown = onTrendShown)
    }
}

/**
 * La bulle de la pesée choisie. La sélection se lit ici et non dans la courbe : chaque pas du
 * doigt ne recompose que la bulle, pas les axes, la légende ni les repères.
 */
@Composable
private fun BoxScope.SelectedBubble(
    selected: () -> Int?,
    points: List<TrendPoint>,
    labels: List<PointLabel>,
    scale: ChartScale,
) {
    val index = selected() ?: return
    ScrubBubble(labels[index], scale.xOf(points[index].date), Modifier.matchParentSize())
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
