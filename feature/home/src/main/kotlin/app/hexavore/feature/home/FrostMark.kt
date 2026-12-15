package app.hexavore.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.theme.NeonTheme
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ce que le calendrier marque en plus des anneaux : la veille vide, les jours qu'un joker a
 * sauvés, et ceux qu'il vient de sauver, à givrer une fois la nouvelle lue.
 */
internal data class CalendarMarks(
    val flagYesterday: Boolean = false,
    val frozen: Set<LocalDate> = emptySet(),
    val frosting: Set<LocalDate> = emptySet(),
    val onFrosted: () -> Unit = {},
)

/** Le givre au temps [t] : le flocon grossit, dépasse un peu, se pose en tournant ; une lueur passe. */
internal data class FrostPose(val scale: Float, val turn: Float, val glow: Float)

internal object FrostMotion {
    private const val OVERSHOOT = 1.15f
    private const val PEAK = 0.6f
    private const val START_TURN = -30f

    fun pose(t: Float): FrostPose {
        val at = t.coerceIn(0f, 1f)
        val scale = if (at < PEAK) OVERSHOOT * at / PEAK else OVERSHOOT + (1f - OVERSHOOT) * (at - PEAK) / (1f - PEAK)
        return FrostPose(scale = scale, turn = START_TURN * (1f - at), glow = sin(PI.toFloat() * at))
    }
}

/**
 * Le flocon d'un jour sauvé par un joker, au centre de sa case vide. [frosting] : il se pose
 * en animation, une fois, puis [onFrosted] ; sinon il est là, immobile.
 */
@Composable
internal fun BoxScope.FrostMark(diameter: Dp, frosting: Boolean, onFrosted: () -> Unit) {
    val ink = MaterialTheme.colorScheme.primary
    val millis = NeonTheme.motion.quarterGlowMillis
    val time = remember { Animatable(if (frosting) 0f else 1f) }
    val done by rememberUpdatedState(onFrosted)

    LaunchedEffect(frosting) {
        if (!frosting) return@LaunchedEffect
        time.snapTo(0f)
        time.animateTo(1f, tween(millis * FROST_SLOWER, easing = LinearEasing))
        done()
    }

    Canvas(modifier = Modifier.align(Alignment.Center).size(diameter)) {
        val pose = FrostMotion.pose(time.value)
        val radius = size.minDimension / 2f
        if (pose.glow > 0f) drawCircle(ink, radius, alpha = pose.glow * GLOW_ALPHA)
        scale(pose.scale) {
            rotate(pose.turn) {
                val arm = radius * ARM
                val stroke = Stroke.toPx()
                repeat(ARMS) { index ->
                    val angle = index * PI.toFloat() / ARMS * 2f
                    val tip = center + Offset(cos(angle) * arm, sin(angle) * arm)
                    drawLine(ink, center, tip, stroke, StrokeCap.Round, alpha = MARK_ALPHA)
                }
            }
        }
    }
}

private const val ARMS = 6

/** Le flocon tient dans l'anneau absent, sans toucher son cerne. */
private const val ARM = 0.42f
private const val MARK_ALPHA = 0.8f
private const val GLOW_ALPHA = 0.35f

/** Plus lent qu'une lueur de quartier : le givre se pose. */
private const val FROST_SLOWER = 2

private val Stroke: Dp = 1.5.dp
