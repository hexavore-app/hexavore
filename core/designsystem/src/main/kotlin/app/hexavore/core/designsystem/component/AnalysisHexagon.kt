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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.domain.nutrition.Macro

/**
 * L'attente d'une analyse : les six quartiers grandissent et se resserrent tour à tour, dans
 * l'ordre du contour, sans changer d'opacité. Sans animation, les six restent à mi-taille.
 * Annoncé comme une attente sans durée.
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
            val grow = turn?.let { AnalysisLight.sizeAt(it.value, index) } ?: STILL
            scale(grow, pivot = center) {
                drawPath(quarterPath(center, radius, macro.axisDegrees), palettes.getValue(macro).base)
            }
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

/** Quel quartier grandit, et à quelle taille, au tour [turn] (de 0 à 6). */
internal object AnalysisLight {
    const val QUARTERS = 6

    /** Les quartiers dans l'ordre du contour, en tournant dans le sens des aiguilles. */
    fun order(): List<Macro> = Macro.entries.sortedBy { (it.axisDegrees % FULL_TURN + FULL_TURN) % FULL_TURN }

    /**
     * La taille du quartier [index] : il part du plus petit, atteint sa pleine taille, tient,
     * puis se resserre. Chaque quartier lit son propre cycle, décalé d'un pas du précédent.
     */
    fun sizeAt(turn: Float, index: Int): Float {
        val phase = ((turn - index) % QUARTERS + QUARTERS) % QUARTERS / QUARTERS
        return when {
            phase < RISE_END -> SMALLEST + (1f - SMALLEST) * ease(phase / RISE_END)
            phase <= HOLD_END -> 1f
            else -> 1f - (1f - SMALLEST) * ease((phase - HOLD_END) / (1f - HOLD_END))
        }
    }

    /** Une courbe douce, plate à ses deux bouts (smoothstep), comme le ease-in-out du canevas. */
    private fun ease(x: Float): Float = x * x * (SMOOTHSTEP - 2f * x)

    private const val FULL_TURN = 360f
    private const val SMALLEST = 0.55f
    private const val RISE_END = 0.12f
    private const val HOLD_END = 0.30f
    private const val SMOOTHSTEP = 3f
}

private const val STILL = 0.775f
private const val FILL = 0.92f
private val Outline: Dp = 1.5.dp
private val AnalysisSize: Dp = 40.dp
