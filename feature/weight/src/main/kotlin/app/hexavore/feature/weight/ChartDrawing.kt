package app.hexavore.feature.weight

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import app.hexavore.domain.usecase.TrendPoint

/** Le cap annoncé, en pointillés d'un bord à l'autre : c'est une droite. */
internal fun DrawScope.drawAim(scale: ChartScale, fromKg: Double, toKg: Double, color: Color) {
    drawLine(
        color = color,
        start = Offset(0f, height(scale.yOf(fromKg))),
        end = Offset(size.width, height(scale.yOf(toKg))),
        strokeWidth = AimWidth.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(AIM_DASH, AIM_GAP)),
    )
}

/** La tendance, d'un bout à l'autre. */
internal fun DrawScope.drawTrend(scale: ChartScale, points: List<TrendPoint>, color: Color) {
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
internal fun DrawScope.drawMeasureLine(scale: ChartScale, points: List<TrendPoint>, color: Color) {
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

/** La pesée choisie : sa ligne sur toute la hauteur, et son point grossi. */
internal fun DrawScope.drawSelection(scale: ChartScale, point: TrendPoint, color: Color) {
    val x = size.width * scale.xOf(point.date)
    drawLine(
        color = color.copy(alpha = SELECTION_LINE_ALPHA),
        start = Offset(x, 0f),
        end = Offset(x, size.height),
        strokeWidth = SelectionLineWidth.toPx(),
    )
    drawCircle(color = color, radius = SelectedRadius.toPx(), center = Offset(x, height(scale.yOf(point.weightKg))))
}

/** Les mesures, discrètes : des points, posés sur leur trait. */
internal fun DrawScope.drawMeasures(scale: ChartScale, points: List<TrendPoint>, color: Color) {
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
private val SelectionLineWidth = 2.dp
private val SelectedRadius = 5.dp
private const val SELECTION_LINE_ALPHA = 0.65f
