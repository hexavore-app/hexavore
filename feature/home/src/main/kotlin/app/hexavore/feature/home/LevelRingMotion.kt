package app.hexavore.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.hexavore.core.designsystem.theme.Motion
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.domain.progress.Level
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Des points gagnés depuis la dernière fois que l'accueil les a montrés. [streak] : la série
 * atteinte, quand elle vient de monter avec eux (le premier plat du jour). [regrew] : ce
 * plat a fait reprendre ce qui pousse, fané par une série cassée.
 */
data class PointsGain(val from: Long, val to: Long, val streak: Int? = null, val regrew: Boolean = false)

/**
 * Où en est l'anneau, en points : un `Float`, pour que la jauge glisse d'un point à
 * l'autre. Au seuil d'un niveau, l'anneau est plein, pas vide : c'est là qu'il éclate.
 */
internal fun ringFraction(points: Float): Float {
    val level = Level.of(points.toLong())
    val into = points - Level.thresholdOf(level.number)
    return if (level.pointsToNext <= 0) 1f else (into / level.pointsToNext).coerceIn(0f, 1f)
}

/**
 * Les points que l'anneau parcourt : d'une traite dans le même niveau ; jusqu'au seuil
 * puis au-delà quand un niveau passe, avec l'éclat entre les deux. Plusieurs niveaux d'un
 * coup n'éclatent qu'une fois, au dernier seuil.
 */
internal fun ringLegs(gain: PointsGain): List<ClosedFloatingPointRange<Float>> {
    val reached = Level.of(gain.to).number
    if (reached <= Level.of(gain.from).number) return listOf(gain.from.toFloat()..gain.to.toFloat())
    val threshold = Level.thresholdOf(reached).toFloat()
    // Juste sous le seuil : `ringFraction` y vaut presque 1, l'anneau plein.
    val full = threshold - FULL_MARGIN
    return listOf(gain.from.toFloat()..full, threshold..gain.to.toFloat())
}

/**
 * Une étincelle de l'anneau : où sur le tour elle est née, son écart à la normale (en
 * tour), combien elle s'est écartée (0 à 1, jusqu'à [reach]), son éclat.
 */
internal data class RingSpark(val turn: Float, val spread: Float, val travel: Float, val reach: Float, val alpha: Float)

internal object RingSparks {
    const val COUNT = 14
    private const val BORN_BY = 0.75f
    private const val LIFE = 0.35f

    /** L'éventail : jusqu'à un huitième de tour de part et d'autre de la normale. */
    private const val SPREAD = 0.25f

    /** Les plus courtes vont à 60 % de la portée, les plus longues à 120 %. */
    private const val REACH_MIN = 0.6f
    private const val REACH_SPAN = 0.6f

    /** Le nombre d'or : des écarts bien répartis, sans hasard qui changerait d'une image à l'autre. */
    private const val GOLDEN = 0.618034f
    private const val SILVER = 0.381966f

    /**
     * L'étincelle [index] au temps [t] d'un tronçon, la jauge allant de [from] à [to] tour :
     * née à la pointe, elle s'écarte et s'éteint. `null` avant sa naissance et après.
     */
    fun at(index: Int, t: Float, from: Float, to: Float): RingSpark? {
        val born = BORN_BY * index / (COUNT - 1)
        val age = (t - born) / LIFE
        if (age < 0f || age > 1f) return null
        val turn = from + (to - from) * FastOutSlowInEasing.transform(born)
        return RingSpark(
            turn = turn,
            spread = SPREAD * ((index * GOLDEN) % 1f - HALF),
            travel = 1f - (1f - age) * (1f - age),
            reach = REACH_MIN + REACH_SPAN * ((index * SILVER) % 1f),
            alpha = 1f - age,
        )
    }

    /** L'éclat de la pointe de la jauge pendant qu'elle avance : monte, puis s'éteint. */
    fun tipGlow(t: Float): Float = sin(PI.toFloat() * t.coerceIn(0f, 1f))

    private const val HALF = 0.5f

    /** L'éclat : l'anneau gonfle puis revient, sur une demi-sinusoïde. */
    fun burstScale(t: Float): Float = 1f + BURST_SWELL * sin(PI.toFloat() * t.coerceIn(0f, 1f))

    private const val BURST_SWELL = 0.28f
}

/**
 * L'anneau pendant qu'il avance : ses points montrés, le tronçon en cours pour les
 * étincelles, l'éclat. Posé par l'accueil, lu au dessin. [center], dans la racine, est le
 * point d'où part la gerbe de la célébration.
 */
@Stable
internal class RingMotion {
    internal var points by mutableStateOf<Float?>(null)
    internal var leg by mutableStateOf(0f..0f)
    internal val legTime = Animatable(1f)
    internal val burst = Animatable(0f)
    internal var center by mutableStateOf<Offset?>(null)

    /** La série à montrer près de l'anneau, le temps du premier tronçon. */
    internal var streak by mutableStateOf<Int?>(null)

    /** Ce qui pousse reprend ses couleurs, de 0 (fané) à 1. */
    internal val regrowth = Animatable(1f)
    internal var regrowing by mutableStateOf(false)

    /** Les couleurs de ce qui pousse : fané tant qu'une reprise attend d'être jouée. */
    fun vigour(gain: PointsGain?): Float = when {
        regrowing -> regrowth.value
        gain?.regrew == true -> 0f
        else -> 1f
    }

    /** La fraction à montrer : celle du mouvement, sinon le départ d'un gain en attente. */
    fun fraction(rest: Float, gain: PointsGain?): Float {
        val shown = points ?: gain?.from?.toFloat()
        return when {
            burst.value > 0f -> 1f
            shown == null -> rest
            else -> ringFraction(shown)
        }
    }

    /** Le niveau à montrer : celui d'avant tant que le gain n'est pas joué. */
    fun level(rest: Level, gain: PointsGain?): Level {
        val shown = points ?: gain?.from?.toFloat() ?: return rest
        return Level.of(shown.toLong())
    }
}

/**
 * Fait avancer l'anneau d'un gain, en même temps que le halo du plat qui l'a apporté, puis
 * le rend : jusqu'au seuil, l'éclat, et le reste du niveau suivant. Rien ne bouge quand
 * l'appareil coupe les animations ; le gain est rendu quand même.
 *
 * Seul le départ relance l'effet : un gain qui grandit pendant qu'il se joue (un palier qui
 * rapporte) se jouera ensuite, depuis où l'anneau s'est arrêté.
 */
@Composable
internal fun rememberRingMotion(gain: PointsGain?, halo: HaloState, onShown: (upTo: Long) -> Unit): RingMotion {
    val ring = remember { RingMotion() }
    val motion = NeonTheme.motion
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latest by rememberUpdatedState(gain)

    LaunchedEffect(gain?.from) {
        val start = latest ?: return@LaunchedEffect
        try {
            lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
            // Avec le halo : il attend parfois que la page remonte.
            snapshotFlow { halo.waiting }.first { !it }
            if (motion.newDishHaloMillis > 0) {
                coroutineScope {
                    if (start.regrew) launch { ring.regrow(motion.regrowthMillis) }
                    ring.climb(start, motion)
                }
            }
        } finally {
            ring.points = null
            ring.streak = null
            ring.regrowing = false
            onShown(start.to)
        }
    }
    return ring
}

/**
 * Le halo du plat neuf et l'anneau qui avance avec lui. Ici, pas sur l'hexagone ni dans la
 * barre du haut : les nouvelles se consomment même quand ils ne sont pas affichés.
 */
@Composable
internal fun rememberArrival(
    news: HomeNews,
    progress: ProgressPanel,
    scroll: ScrollState,
): Pair<HaloState, RingMotion> {
    val halo = rememberNewDishHalo(news.newDish, scroll, news.onNewDishShown)
    return halo to rememberRingMotion(progress.gain, halo, progress.onGainShown)
}

/** Le premier tronçon avec la série, puis l'éclat et le reste quand un niveau passe. */
private suspend fun RingMotion.climb(start: PointsGain, motion: Motion) {
    val legs = ringLegs(start)
    streak = start.streak
    play(legs.first(), motion.newDishHaloMillis)
    streak = null
    if (legs.size > 1) {
        burst.snapTo(0f)
        burst.animateTo(1f, tween(motion.levelBurstMillis, easing = LinearEasing))
        burst.snapTo(0f)
        play(legs.last(), motion.gaugeValueMillis)
    }
}

/** Le dessin fané se redresse et reprend ses couleurs. */
private suspend fun RingMotion.regrow(millis: Int) {
    regrowing = true
    regrowth.snapTo(0f)
    regrowth.animateTo(1f, tween(millis, easing = Motion.GaugeEasing))
    regrowing = false
}

private suspend fun RingMotion.play(leg: ClosedFloatingPointRange<Float>, millis: Int) {
    this.leg = leg
    points = leg.start
    legTime.snapTo(0f)
    legTime.animateTo(1f, tween(millis, easing = LinearEasing)) {
        points = leg.start + (leg.endInclusive - leg.start) * FastOutSlowInEasing.transform(value)
    }
}

/** Assez pour que l'anneau paraisse plein, sans franchir le seuil. */
private const val FULL_MARGIN = 0.001f
