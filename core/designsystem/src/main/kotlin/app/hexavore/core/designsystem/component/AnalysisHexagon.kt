package app.hexavore.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.domain.nutrition.Macro

/**
 * L'attente d'une analyse : les six quartiers s'allument tour à tour, dans l'ordre du
 * contour. C'est la seule boucle de l'application. Sans animation, les six restent
 * mi-allumés. Annoncé comme une attente sans durée.
 */
@Composable
fun AnalysisHexagon(modifier: Modifier = Modifier, size: Dp = AnalysisSize) {
    val step = NeonTheme.motion.analysisStepMillis
    val palettes = Macro.entries.associateWith { NeonTheme.macros[it] }
    val outline = MaterialTheme.colorScheme.outline
    val order = remember { AnalysisLight.order() }
    val turn = if (step > 0) rememberTurn(step) else null

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
    ) {
        val radius = this.size.minDimension / 2f * FILL
        order.forEachIndexed { index, macro ->
            val lit = turn?.let { AnalysisLight.at(it.value, index) } ?: STILL
            val base = palettes.getValue(macro).base
            drawPath(
                quarterPath(center, radius, macro.axisDegrees),
                base.copy(alpha = base.alpha * (FLOOR + (1f - FLOOR) * lit)),
            )
        }
        drawPath(hexagonPath(center, radius), outline, style = Stroke(width = Outline.toPx()))
    }
}

@Composable
private fun rememberTurn(step: Int): State<Float> = rememberInfiniteTransition(label = "attente d une analyse")
    .animateFloat(
        initialValue = 0f,
        targetValue = AnalysisLight.QUARTERS.toFloat(),
        animationSpec = infiniteRepeatable(tween(step * AnalysisLight.QUARTERS, easing = LinearEasing)),
        label = "tour de l hexagone",
    )

/** Quel quartier luit, et combien, au tour [turn] (de 0 à 6). */
internal object AnalysisLight {
    const val QUARTERS = 6

    /** Un quartier s'éteint sur deux pas : une traîne derrière celui qui s'allume. */
    private const val TRAIL = 2f

    /** Les quartiers dans l'ordre du contour, en tournant dans le sens des aiguilles. */
    fun order(): List<Macro> = Macro.entries.sortedBy { (it.axisDegrees % FULL_TURN + FULL_TURN) % FULL_TURN }

    fun at(turn: Float, index: Int): Float {
        val since = ((turn - index) % QUARTERS + QUARTERS) % QUARTERS
        return (1f - since / TRAIL).coerceAtLeast(0f)
    }

    private const val FULL_TURN = 360f
}

private const val FLOOR = 0.15f
private const val STILL = 0.5f
private const val FILL = 0.92f
private val Outline: Dp = 1.5.dp
private val AnalysisSize: Dp = 40.dp
