package app.hexavore.feature.scan

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.theme.NeonTheme

/**
 * La ligne de visée, qui balaie la zone du code tant que rien n'est lu : une attente
 * d'analyse, seule boucle permise. Sans animation, elle reste au milieu.
 */
@Composable
internal fun BoxScope.SightLine() {
    val ink = MaterialTheme.colorScheme.primary
    val millis = NeonTheme.motion.analysisStepMillis * SWEEP_STEPS
    val sweep = if (millis > 0) {
        rememberInfiniteTransition(label = "ligne de visee").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(millis, easing = LinearEasing), RepeatMode.Reverse),
            label = "balayage",
        )
    } else {
        null
    }

    Canvas(Modifier.matchParentSize().testTag(ScanTestTags.SIGHT)) {
        val zone = ScanZone.of(size.width, size.height)
        val y = zone.top + zone.height * (sweep?.value ?: MIDDLE)
        drawLine(
            color = ink,
            start = Offset(zone.left, y),
            end = Offset(zone.left + zone.width, y),
            strokeWidth = LineWidth.toPx(),
            cap = StrokeCap.Round,
            alpha = LINE_ALPHA,
        )
    }
}

/** Le code lu : un éclair cyan sur l'image figée, et une coche qui se trace au centre. */
@Composable
internal fun FoundFlash() {
    val ink = MaterialTheme.colorScheme.primary
    val millis = NeonTheme.motion.scanFlashMillis
    val time = remember { Animatable(if (millis > 0) 0f else 1f) }
    LaunchedEffect(Unit) { time.animateTo(1f, tween(millis, easing = LinearEasing)) }

    Canvas(Modifier.fillMaxSize().testTag(ScanTestTags.FOUND)) {
        val pose = ScanFlash.pose(time.value)
        drawRect(ink, alpha = pose.flash * FLASH_ALPHA)
        val side = size.minDimension * CHECK_SIDE
        val origin = Offset(center.x - side / 2f, center.y - side / 2f)
        val check = Path().apply {
            CheckStroke.forEachIndexed { index, (x, y) ->
                val point = Offset(origin.x + side * x, origin.y + side * y)
                if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
            }
        }
        val measure = PathMeasure().apply { setPath(check, false) }
        val traced = Path()
        measure.getSegment(0f, measure.length * pose.check, traced, true)
        drawPath(traced, ink, style = Stroke(CheckWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** La zone où viser : une bande large et peu haute au centre de l'image. */
internal data class ScanZone(val left: Float, val top: Float, val width: Float, val height: Float) {
    companion object {
        fun of(width: Float, height: Float): ScanZone {
            val w = width * ZONE_WIDTH
            val h = minOf(height * ZONE_HEIGHT, w * ZONE_RATIO)
            return ScanZone((width - w) / 2f, (height - h) / 2f, w, h)
        }
    }
}

/** L'éclair au temps [t] : il part fort et s'éteint ; la coche se trace dans la première moitié. */
internal data class FlashPose(val flash: Float, val check: Float)

internal object ScanFlash {
    private const val CHECK_BY = 0.5f

    fun pose(t: Float): FlashPose {
        val at = t.coerceIn(0f, 1f)
        return FlashPose(flash = 1f - at, check = (at / CHECK_BY).coerceAtMost(1f))
    }
}

/** La coche, en fractions de son carré : le pied, le creux, la pointe. */
private val CheckStroke = listOf(0f to 0.55f, 0.38f to 0.9f, 1f to 0.15f)

private const val SWEEP_STEPS = 8
private const val MIDDLE = 0.5f
private const val LINE_ALPHA = 0.9f
private const val FLASH_ALPHA = 0.35f
private const val CHECK_SIDE = 0.18f
private const val ZONE_WIDTH = 0.8f
private const val ZONE_HEIGHT = 0.3f
private const val ZONE_RATIO = 0.6f
private val LineWidth: Dp = 2.dp
private val CheckWidth: Dp = 6.dp
