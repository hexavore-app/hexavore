package app.hexavore.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.NewDish
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Une pose du halo : le battement de l'hexagone, l'anneau qui s'élargit, et l'étiquette des
 * calories qui monte (0 : en bas, 1 : en haut).
 */
internal data class HaloPose(
    val beat: Float = 1f,
    val ringScale: Float = NewDishHalo.RING_TO,
    val ringAlpha: Float = 0f,
    val labelRise: Float = 1f,
    val labelAlpha: Float = 0f,
) {
    companion object {
        /** Le repos, où tout finit : l'hexagone à sa taille, rien d'autre de visible. */
        val REST = HaloPose()
    }
}

/**
 * Le halo d'un nouveau plat, sur le temps de 0 à 1 : l'hexagone bat une fois, un anneau
 * s'élargit en s'effaçant, « +420 kcal » monte. Les trois partent ensemble ; le battement
 * dure la moitié du temps, l'anneau un peu plus des trois quarts, l'étiquette tout.
 */
internal object NewDishHalo {
    private const val BEAT_END = 0.5f
    private const val BEAT_PEAK = 0.35f
    private const val BEAT_SCALE = 1.07f

    private const val RING_END = 0.78f
    const val RING_FROM = 0.85f
    const val RING_TO = 1.45f
    private const val RING_ALPHA = 0.9f

    private const val LABEL_SHOWN = 0.25f

    /** Le rayon de l'anneau à l'échelle 1, en fraction du petit côté de l'hexagone. */
    const val RING_RADIUS = 0.42f

    /** La hauteur de l'étiquette, en fraction de l'hexagone : sous le centre, puis plus haut. */
    const val LABEL_FROM_Y = 0.88f
    const val LABEL_TO_Y = 0.61f

    /** La pose à l'instant [t]. */
    fun pose(t: Float): HaloPose {
        val at = t.coerceIn(0f, 1f)

        val b = (at / BEAT_END).coerceAtMost(1f)
        val beat = if (b < BEAT_PEAK) {
            lerp(1f, BEAT_SCALE, easeOut(b / BEAT_PEAK))
        } else {
            lerp(BEAT_SCALE, 1f, easeOut((b - BEAT_PEAK) / (1f - BEAT_PEAK)))
        }

        val ring = easeOut((at / RING_END).coerceAtMost(1f))
        val labelAlpha = if (at < LABEL_SHOWN) at / LABEL_SHOWN else 1f - (at - LABEL_SHOWN) / (1f - LABEL_SHOWN)

        return HaloPose(
            beat = beat,
            ringScale = lerp(RING_FROM, RING_TO, ring),
            ringAlpha = lerp(RING_ALPHA, 0f, ring),
            labelRise = easeOut(at),
            labelAlpha = labelAlpha,
        )
    }

    private fun easeOut(f: Float) = 1f - (1f - f) * (1f - f) * (1f - f)

    // Exact aux deux bouts : le repos se compare sans tolérance.
    private fun lerp(a: Float, b: Float, f: Float) = a * (1f - f) + b * f
}

/**
 * Le halo en cours : son temps et ce que dit l'étiquette. Posé par l'accueil, lu au dessin.
 * [waiting] : une nouvelle attend son tour (le premier plan, la page qui remonte) ; l'anneau
 * de niveau part avec le halo, pas avant. [fresh] : le plat dont la ligne doit s'illuminer
 * quand elle paraîtra. [settling] : l'hexagone joue encore ce qui vient d'être atteint ; la
 * célébration attend.
 */
@Stable
internal class HaloState {
    internal val time = Animatable(1f)
    internal var label by mutableStateOf("")
    internal var waiting by mutableStateOf(false)
    internal var fresh by mutableStateOf<DishId?>(null)
    internal var settling by mutableStateOf(false)
}

/**
 * Joue le halo une fois par nouvelle, puis la consomme, même quand l'appareil coupe les
 * animations ou que l'hexagone n'est pas affiché : une nouvelle gardée se jouerait plus tard,
 * hors de propos. La page remonte d'abord jusqu'à l'hexagone et y reste ; la ligne du plat
 * s'illumine ensuite, quand on la fait paraître.
 */
@Composable
internal fun rememberNewDishHalo(news: NewDish?, scroll: ScrollState, onShown: () -> Unit): HaloState {
    val halo = remember { HaloState() }
    val duration = NeonTheme.motion.newDishHaloMillis
    val label = news?.let { stringResource(R.string.home_new_dish_kcal, it.kcal.roundToInt()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(news) {
        if (news == null) return@LaunchedEffect
        halo.waiting = true
        try {
            // Au premier plan : au retour de la validation, l'accueil sort encore d'un fondu.
            lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
            if (duration > 0) {
                if (scroll.value > 0) scroll.animateScrollTo(0)
                halo.waiting = false
                halo.label = label.orEmpty()
                halo.time.snapTo(0f)
                halo.time.animateTo(1f, tween(durationMillis = duration, easing = LinearEasing))
                halo.fresh = news.dishId
            }
        } finally {
            halo.waiting = false
            onShown()
        }
    }
    return halo
}

/**
 * L'anneau derrière l'hexagone, l'étiquette devant, le battement sur le tout. La pose se lit
 * au dessin : le halo ne recompose rien. Dessiné seulement, donc muet pour TalkBack : le
 * chiffre restant, lui, a déjà changé.
 */
internal fun Modifier.newDishHalo(halo: HaloState): Modifier = composed {
    val color = NeonTheme.macros.calories.base
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge.copy(color = color)
    val text = remember(halo.label, style) { measurer.measure(halo.label, style) }

    this
        .drawWithContent {
            val pose = NewDishHalo.pose(halo.time.value)
            if (pose.ringAlpha > 0f) {
                drawCircle(
                    color = color,
                    radius = size.minDimension * NewDishHalo.RING_RADIUS * pose.ringScale,
                    alpha = pose.ringAlpha,
                    style = Stroke(width = RingWidth.toPx()),
                )
            }
            drawContent()
            if (pose.labelAlpha > 0f) {
                val y = size.height *
                    (NewDishHalo.LABEL_FROM_Y + (NewDishHalo.LABEL_TO_Y - NewDishHalo.LABEL_FROM_Y) * pose.labelRise)
                val padX = LabelPaddingX.toPx()
                val padY = LabelPaddingY.toPx()
                val chip = Size(text.size.width + 2 * padX, text.size.height + 2 * padY)
                val topLeft = Offset((size.width - chip.width) / 2f, y - chip.height / 2f)
                drawRoundRect(
                    color = color,
                    topLeft = topLeft,
                    size = chip,
                    cornerRadius = CornerRadius(chip.height / 2f),
                    alpha = pose.labelAlpha * LABEL_CHIP_ALPHA,
                )
                drawText(text, topLeft = Offset(topLeft.x + padX, topLeft.y + padY), alpha = pose.labelAlpha)
            }
        }
        .graphicsLayer {
            val beat = NewDishHalo.pose(halo.time.value).beat
            scaleX = beat
            scaleY = beat
        }
}

private val RingWidth = 2.dp
private val LabelPaddingX = 10.dp
private val LabelPaddingY = 4.dp

/** Le fond de l'étiquette : la teinte des calories, à peine posée sur le fond. */
private const val LABEL_CHIP_ALPHA = 0.16f

/**
 * La ligne du plat neuf s'illumine une fois, quand elle paraît pour de bon (plus de la
 * moitié visible) : tout de suite si elle est déjà là, sinon quand on y descend.
 */
internal fun Modifier.freshDishGlow(halo: HaloState, dish: DishId): Modifier = composed {
    if (halo.fresh != dish) return@composed this
    val glow = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(false) }
    val duration = NeonTheme.motion.newDishHaloMillis
    val color = NeonTheme.macros.calories.base

    LaunchedEffect(shown) {
        if (!shown) return@LaunchedEffect
        glow.animateTo(1f, tween(durationMillis = duration, easing = LinearEasing))
        halo.fresh = null
    }

    this
        .onGloballyPositioned { if (!shown) shown = it.boundsInWindow().height > it.size.height * SHOWN_SHARE }
        .drawBehind {
            val alpha = sin(PI.toFloat() * glow.value)
            if (alpha <= 0f) return@drawBehind
            val reach = GlowReach.toPx()
            val topLeft = Offset(-reach, -reach)
            val box = Size(size.width + 2 * reach, size.height + 2 * reach)
            val corner = CornerRadius(GlowCorner.toPx())
            drawRoundRect(color, topLeft, box, corner, alpha = alpha * GLOW_FILL_ALPHA)
            drawRoundRect(color, topLeft, box, corner, alpha = alpha, style = Stroke(RingWidth.toPx()))
        }
}

/** La part de la ligne qui doit être visible pour qu'elle compte comme vue. */
private const val SHOWN_SHARE = 0.5f

/** Le fond de la lueur, à peine posé ; le trait, lui, va jusqu'au plein. */
private const val GLOW_FILL_ALPHA = 0.1f

/** La lueur déborde un peu de la ligne, qui n'a pas de marge à elle. */
private val GlowReach = 6.dp
private val GlowCorner = 12.dp
