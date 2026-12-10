package app.hexavore.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import app.hexavore.core.designsystem.theme.NeonTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.sign

/**
 * Le jour qu'un glissement désigne, ou `null`. Vers la gauche, le lendemain. Ni après
 * aujourd'hui, ni avant ce que le calendrier sait montrer.
 *
 * @param shown le jour affiché, déjà résolu.
 * @param forward vers la gauche, donc vers demain.
 */
internal fun dayAfterSwipe(shown: LocalDate, today: LocalDate, earliest: LocalDate, forward: Boolean): LocalDate? =
    when {
        forward -> shown.plusDays(1).takeIf { it <= today }
        else -> shown.minusDays(1).takeIf { it >= earliest }
    }

/**
 * Le glissement emporte-t-il la journée ? Par la distance (un quart de l'écran) ou par la
 * vitesse, si elle va dans le sens du déplacement.
 */
internal fun swipeCarries(offset: Float, velocity: Float, width: Float): Boolean =
    abs(offset) >= width * SWIPE_FRACTION || (abs(velocity) >= SWIPE_VELOCITY && sign(velocity) == sign(offset))

/** Le quart de la largeur : en deçà, c'est une hésitation. */
private const val SWIPE_FRACTION = 0.25f

/** Pixels par seconde. Un geste vif de lecture, pas un frôlement. */
private const val SWIPE_VELOCITY = 800f

/** Ce qui reste d'un glissement refusé : le tiers, pour qu'il se sente sans aboutir. */
private const val REFUSED_RESISTANCE = 3f

/**
 * Où en est le glissement, pour le titre, qui est au-dessus du calendrier et ne peut pas
 * être dans le geste. [progress] va de 0 (en place) à 1 (toute la largeur).
 */
@Stable
internal class DaySwipeState {
    val offset: Animatable<Float, AnimationVector1D> = Animatable(0f)

    /** La largeur de la journée, écrite par [SwipingDay] qui est le seul à la mesurer. */
    var width: Float by mutableFloatStateOf(0f)

    val progress: Float
        get() = if (width <= 0f) 0f else (abs(offset.value) / width).coerceIn(0f, 1f)
}

@Composable
internal fun rememberDaySwipe(): DaySwipeState = remember { DaySwipeState() }

/**
 * La journée qui suit le doigt et cède la place à sa voisine. Vers une borne, la page
 * résiste (un tiers) et revient. La voisine n'est pas dessinée pendant le geste.
 */
@Composable
internal fun SwipingDay(
    state: DaySwipeState,
    shown: LocalDate,
    today: LocalDate,
    earliest: LocalDate,
    onDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val offset = state.offset
    val scope = rememberCoroutineScope()
    // Zero si l'appareil demande moins de mouvement.
    val glissement = NeonTheme.motion.daySwipeMillis

    BoxWithConstraints(modifier) {
        val width = with(LocalDensity.current) { maxWidth.toPx() }
        // Portee par l'etat, pour le titre.
        LaunchedEffect(width) { state.width = width }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        // `snapTo` : l'animation cede au doigt.
                        scope.launch { offset.snapTo(dragged(offset.value, delta, shown, today, earliest)) }
                    },
                    onDragStopped = { velocity ->
                        val forward = offset.value < 0f
                        val target = dayAfterSwipe(shown, today, earliest, forward)
                        if (target != null && swipeCarries(offset.value, velocity, width)) {
                            offset.carryTo(target, forward, width, glissement, onDay)
                        } else {
                            offset.animateTo(0f, tween(glissement))
                        }
                    },
                )
                .graphicsLayer { translationX = offset.value },
            content = { content() },
        )
    }
}

/** Le déplacement, divisé par trois vers une borne. */
private fun dragged(current: Float, delta: Float, shown: LocalDate, today: LocalDate, earliest: LocalDate): Float {
    val wanted = current + delta
    val refused = dayAfterSwipe(shown, today, earliest, forward = wanted < 0f) == null
    return if (refused) wanted / REFUSED_RESISTANCE else wanted
}

/** La journée sort, l'autre entre ; la date change entre les deux moitiés. */
private suspend fun Animatable<Float, *>.carryTo(
    target: LocalDate,
    forward: Boolean,
    width: Float,
    millis: Int,
    onDay: (LocalDate) -> Unit,
) {
    val sortie = if (forward) -width else width
    animateTo(sortie, tween(millis))
    onDay(target)
    snapTo(-sortie)
    animateTo(0f, tween(millis))
}
