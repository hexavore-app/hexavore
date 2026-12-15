package app.hexavore.feature.home

import androidx.compose.animation.core.Animatable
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
import app.hexavore.core.designsystem.component.GaugeMotion
import app.hexavore.core.designsystem.component.levelLegs
import app.hexavore.core.designsystem.theme.Motion
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.domain.progress.Level
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Des points gagnés depuis la dernière fois que l'accueil les a montrés. [streak] : la série
 * atteinte, quand elle vient de monter avec eux (le premier plat du jour). [regrew] : ce
 * plat a fait reprendre ce qui pousse, fané par une série cassée.
 */
data class PointsGain(val from: Long, val to: Long, val streak: Int? = null, val regrew: Boolean = false)

/**
 * L'anneau pendant qu'il avance : sa jauge ([GaugeMotion]), la série montrée le temps du
 * premier tronçon, la reprise de ce qui pousse. Posé par l'accueil, lu au dessin.
 * [center], dans la racine, est le point d'où part la gerbe de la célébration.
 */
@Stable
internal class RingMotion {
    internal val gauge = GaugeMotion()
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
    fun fraction(rest: Float, gain: PointsGain?): Float = gauge.fraction(rest, gain?.from)

    /** Le niveau à montrer : celui d'avant tant que le gain n'est pas joué. */
    fun level(rest: Level, gain: PointsGain?): Level = gauge.level(rest, gain?.from)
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
            ring.gauge.rest()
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
    val legs = levelLegs(start.from, start.to)
    streak = start.streak
    gauge.play(legs.first(), motion.newDishHaloMillis)
    streak = null
    if (legs.size > 1) {
        gauge.burst(motion.levelBurstMillis)
        gauge.play(legs.last(), motion.gaugeValueMillis)
    }
}

/** Le dessin fané se redresse et reprend ses couleurs. */
private suspend fun RingMotion.regrow(millis: Int) {
    regrowing = true
    regrowth.snapTo(0f)
    regrowth.animateTo(1f, tween(millis, easing = Motion.GaugeEasing))
    regrowing = false
}
