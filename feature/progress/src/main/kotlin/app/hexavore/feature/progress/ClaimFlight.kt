package app.hexavore.feature.progress

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.component.GaugeMotion
import app.hexavore.core.designsystem.component.rememberHaptics
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.domain.progress.Badge
import kotlin.math.PI
import kotlin.math.sin

/** Une étincelle en vol : où elle est (dans la racine), son éclat, sa taille relative. */
internal data class FlightSpark(val at: Offset, val alpha: Float, val scale: Float)

/**
 * Les étincelles d'une récompense, du bouton à la jauge : chacune part un peu après la
 * précédente et suit une courbe, d'un côté ou de l'autre du trait droit.
 */
internal object ClaimFlight {
    const val COUNT = 6
    private const val STAGGER = 0.08f
    private const val LIFE = 1f - STAGGER * (COUNT - 1)

    /** Le bombé de la courbe, en part de la distance, et l'écart d'une étincelle à l'autre. */
    private const val LIFT = 0.3f
    private const val SPREAD = 0.15f
    private const val SIDES = 3

    /** Elles rapetissent en arrivant : la jauge les absorbe. */
    private const val SHRINK = 0.5f

    /** L'étincelle [index] au temps [t] du vol, de [from] à [to]. `null` avant son départ et après. */
    fun at(index: Int, t: Float, from: Offset, to: Offset): FlightSpark? {
        val local = (t - STAGGER * index) / LIFE
        if (local < 0f || local > 1f) return null
        val eased = FastOutSlowInEasing.transform(local)
        val delta = to - from
        val bend = LIFT + SPREAD * (index % SIDES - 1)
        val control = from + delta / 2f + Offset(-delta.y, delta.x) * bend
        val rest = 1f - eased
        val at = from * (rest * rest) + control * (2f * rest * eased) + to * (eased * eased)
        return FlightSpark(at, alpha = sin(PI.toFloat() * local), scale = 1f - SHRINK * eased)
    }
}

/**
 * Une récompense en train d'être versée : les étincelles en vol, puis la jauge qui monte.
 * Les positions sont dans la racine : le bouton touché, l'anneau, le haut de la zone qui
 * défile.
 */
@Stable
internal class ClaimMotion {
    val gauge = GaugeMotion()
    internal val flight = Animatable(0f)
    internal var source by mutableStateOf<Offset?>(null)
    internal var ringCentre by mutableStateOf<Offset?>(null)
    internal var viewportTop by mutableFloatStateOf(0f)
    internal var origin by mutableStateOf(Offset.Zero)
    internal val buttons = mutableStateMapOf<Badge, Offset>()
}

/**
 * Joue [gain] : la page remonte si l'anneau est hors de vue, les étincelles filent, la jauge
 * monte (et éclate si un niveau passe), puis [onShown]. Rien ne bouge quand l'appareil coupe
 * les animations ; la récompense est rendue quand même.
 */
@Composable
internal fun rememberClaimMotion(gain: ClaimGain?, scroll: ScrollState, onShown: () -> Unit): ClaimMotion {
    val motion = remember { ClaimMotion() }
    val timing = NeonTheme.motion
    val haptics = rememberHaptics()
    val shown by rememberUpdatedState(onShown)

    LaunchedEffect(gain?.badge, gain?.from) {
        val start = gain ?: return@LaunchedEffect
        try {
            haptics.confirm()
            var from = motion.buttons[start.badge]
            val ring = motion.ringCentre
            if (ring != null && ring.y < motion.viewportTop) {
                val before = scroll.value
                scroll.animateScrollTo(0)
                // Le bouton descend d'autant que la page remonte.
                from = from?.plus(Offset(0f, (before - scroll.value).toFloat()))
            }
            motion.source = from
            motion.flight.snapTo(0f)
            motion.flight.animateTo(1f, tween(timing.claimFlightMillis, easing = LinearEasing))
            motion.source = null
            motion.gauge.climb(
                from = start.from,
                to = start.to,
                legMillis = timing.claimClimbMillis,
                burstMillis = timing.levelBurstMillis,
                restMillis = timing.gaugeValueMillis,
            )
        } finally {
            motion.source = null
            motion.gauge.rest()
            shown()
        }
    }
    return motion
}

/** Où commence la page, pour ramener les positions de la racine à elle. */
internal fun Modifier.claimOrigin(motion: ClaimMotion): Modifier =
    onGloballyPositioned { motion.origin = it.positionInRoot() }

/** Les étincelles en vol, par-dessus tout l'écran. */
internal fun Modifier.claimSparks(motion: ClaimMotion, inks: List<Color>): Modifier = drawWithContent {
    drawContent()
    val from = motion.source ?: return@drawWithContent
    val to = motion.ringCentre ?: return@drawWithContent
    val t = motion.flight.value
    val radius = SparkRadius.toPx()
    repeat(ClaimFlight.COUNT) { index ->
        val spark = ClaimFlight.at(index, t, from, to) ?: return@repeat
        val ink = inks[index % inks.size]
        val at = spark.at - motion.origin
        drawCircle(ink, radius * spark.scale * HALO, at, alpha = spark.alpha * HALO_ALPHA)
        drawCircle(ink, radius * spark.scale, at, alpha = spark.alpha)
    }
}

private val SparkRadius: Dp = 3.dp
private const val HALO = 2.5f
private const val HALO_ALPHA = 0.3f
