package app.hexavore.feature.entry

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import app.hexavore.core.designsystem.theme.Motion
import app.hexavore.core.designsystem.theme.NeonTheme

/**
 * Les lignes d'une proposition de l'IA sortent une à une de la photo (ou de la phrase), et
 * le total compte avec elles. Une horloge commune : une ligne composée tard, plus bas dans
 * la liste, est déjà arrivée.
 */
@Stable
internal class LineArrival(private val arrivalMillis: Int, private val staggerMillis: Int, playing: Boolean) {
    private var count by mutableStateOf(1)
    private val clock = Animatable(if (playing) 0f else Float.MAX_VALUE)

    /** Le bas de la photo ou de la phrase, dans la fenêtre : d'où partent les lignes. */
    var source by mutableStateOf<Offset?>(null)

    /** L'avancée de la ligne de rang [index], de 0 à 1. Lue au dessin. */
    fun progress(index: Int): Float = LineArrivalTiming.progress(clock.value, index, arrivalMillis, staggerMillis)

    /** La part du total déjà comptée, de 0 à 1. */
    fun counted(): Float {
        val total = LineArrivalTiming.total(count, arrivalMillis, staggerMillis)
        return if (total <= 0) 1f else (clock.value / total).coerceIn(0f, 1f)
    }

    suspend fun play(lines: Int) {
        count = lines
        val total = LineArrivalTiming.total(lines, arrivalMillis, staggerMillis)
        clock.snapTo(0f)
        clock.animateTo(total.toFloat(), tween(total, easing = LinearEasing))
    }
}

internal object LineArrivalTiming {
    fun total(count: Int, arrival: Int, stagger: Int): Int = arrival + stagger * (count - 1).coerceAtLeast(0)

    fun progress(elapsed: Float, index: Int, arrival: Int, stagger: Int): Float =
        if (arrival <= 0) 1f else ((elapsed - index * stagger) / arrival).coerceIn(0f, 1f)
}

/**
 * L'arrivée, jouée une fois par proposition : pas au retour d'une rotation, pas sur un plat
 * relu. Sans animation, tout est déjà là.
 */
@Composable
internal fun rememberLineArrival(proposal: Boolean, lines: Int): LineArrival {
    val motion = NeonTheme.motion
    var played by rememberSaveable { mutableStateOf(!proposal || motion.lineArrivalMillis == 0) }
    val arrival = remember { LineArrival(motion.lineArrivalMillis, motion.lineStaggerMillis, playing = !played) }
    LaunchedEffect(Unit) {
        if (played) return@LaunchedEffect
        arrival.play(lines)
        played = true
    }
    return arrival
}

/** Ce d'où les lignes sortent : la photo, ou la phrase quand il n'y en a pas. */
internal fun Modifier.arrivalSource(arrival: LineArrival): Modifier = onGloballyPositioned {
    val at = it.positionInRoot()
    arrival.source = Offset(at.x + it.size.width / 2f, at.y + it.size.height.toFloat())
}

/**
 * Une ligne qui sort de [LineArrival.source] : petite et transparente, elle glisse jusqu'à
 * sa place. La position se mesure avant la couche, sans le déplacement qu'elle ajoute.
 */
internal fun Modifier.arriving(arrival: LineArrival, index: Int): Modifier = composed {
    var top by remember { mutableStateOf<Offset?>(null) }
    onGloballyPositioned {
        val at = it.positionInRoot()
        top = Offset(at.x + it.size.width / 2f, at.y)
    }.graphicsLayer {
        val progress = arrival.progress(index)
        if (progress >= 1f) return@graphicsLayer
        val eased = Motion.DecelerateEasing.transform(progress)
        val from = arrival.source
        val to = top
        if (from != null && to != null) {
            translationX = (from.x - to.x) * (1f - eased)
            translationY = (from.y - to.y) * (1f - eased)
        }
        val scale = START_SCALE + (1f - START_SCALE) * eased
        scaleX = scale
        scaleY = scale
        alpha = eased
        transformOrigin = TopCentre
    }
}

private const val START_SCALE = 0.3f

/** La ligne grandit depuis le milieu de son bord haut, côté photo. */
private val TopCentre = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 0f)
