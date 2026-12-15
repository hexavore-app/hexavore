package app.hexavore.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.theme.MacroPalette
import app.hexavore.domain.nutrition.Macro
import kotlin.math.PI
import kotlin.math.sin

/**
 * Les deux moments de l'hexagone, joués une fois par l'écran qui le porte : un quartier qui
 * entre dans sa fourchette luit, et une journée qui devient parfaite fait passer un trait
 * d'or sur tout le contour. Lus au dessin : rien ne recompose.
 */
@Stable
class HexagonMoments {
    internal var glowing by mutableStateOf<Set<Macro>>(emptySet())
    internal val glow = Animatable(0f)
    internal val trace = Animatable(0f)

    /** La lueur des quartiers [glowing], puis le trait d'or si [perfect]. */
    suspend fun play(glowing: Set<Macro>, perfect: Boolean, glowMillis: Int, traceMillis: Int) {
        if (glowing.isNotEmpty() && glowMillis > 0) {
            this.glowing = glowing
            glow.snapTo(0f)
            glow.animateTo(1f, tween(glowMillis, easing = LinearEasing))
            this.glowing = emptySet()
        }
        if (perfect && traceMillis > 0) {
            trace.snapTo(0f)
            trace.animateTo(1f, tween(traceMillis, easing = LinearEasing))
            trace.snapTo(0f)
        }
    }
}

/** Le trait d'or au temps [t] : la part du contour tracée, et son éclat. */
internal data class TracePose(val drawn: Float, val alpha: Float)

internal object PerfectTrace {
    /** Le tour se trace sur les trois cinquièmes du temps, puis s'efface. */
    private const val DRAWN_BY = 0.6f

    fun pose(t: Float): TracePose {
        val at = t.coerceIn(0f, 1f)
        if (at <= 0f) return TracePose(0f, 0f)
        val drawn = (at / DRAWN_BY).coerceAtMost(1f)
        val eased = 1f - (1f - drawn) * (1f - drawn)
        val alpha = if (at <= DRAWN_BY) 1f else 1f - (at - DRAWN_BY) / (1f - DRAWN_BY)
        return TracePose(eased, alpha)
    }
}

/** La lueur d'un quartier : monte puis retombe, sur une demi-sinusoïde. */
internal fun quarterFlash(t: Float): Float = sin(PI.toFloat() * t.coerceIn(0f, 1f))

/**
 * Par-dessus la figure : les quartiers qui luisent (rayon donné par [quarterRadius]), puis
 * le trait d'or sur le contour de rayon [outline].
 */
internal fun DrawScope.drawMoments(
    moments: HexagonMoments,
    centre: Offset,
    outline: Float,
    quarterRadius: (Macro) -> Float,
    palettes: Map<Macro, MacroPalette>,
    gold: Color,
) {
    val flash = quarterFlash(moments.glow.value)
    if (flash > 0f) {
        moments.glowing.forEach { macro ->
            val palette = palettes.getValue(macro)
            val path = quarterPath(centre, quarterRadius(macro), macro.axisDegrees)
            drawPath(path, palette.base, alpha = flash * FLASH_FILL_ALPHA)
            drawPath(path, palette.base, alpha = flash, style = Stroke(FlashWidth.toPx(), join = StrokeJoin.Round))
        }
    }

    val trace = PerfectTrace.pose(moments.trace.value)
    if (trace.alpha > 0f) {
        val whole = hexagonPath(centre, outline)
        val measure = PathMeasure().apply { setPath(whole, false) }
        val part = Path().also { measure.getSegment(0f, measure.length * trace.drawn, it, true) }
        val wide = Stroke(TraceWidth.toPx() * TRACE_HALO, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(part, gold, alpha = trace.alpha * TRACE_HALO_ALPHA, style = wide)
        drawPath(part, gold, alpha = trace.alpha, style = Stroke(TraceWidth.toPx(), cap = StrokeCap.Round))
    }
}

private val FlashWidth: Dp = 3.dp
private const val FLASH_FILL_ALPHA = 0.45f

private val TraceWidth: Dp = 3.dp

/** Le halo du trait : trois fois plus large, à peine posé. */
private const val TRACE_HALO = 3f
private const val TRACE_HALO_ALPHA = 0.3f
