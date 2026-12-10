package app.hexavore.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.hexavore.domain.nutrition.Macro
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

// Ce qu'un doigt désigne sur la figure, et où se pose la bulle qui la commente.

/**
 * Le quartier qu'un appui désigne, ou `null` hors de la figure. Par l'angle : les six
 * secteurs couvrent tout le disque, lettres comprises, et la distance seule dit si l'appui
 * est dedans.
 *
 * @param reach le rayon au-delà duquel l'appui est dehors : celui des lettres.
 */
internal fun macroAt(tap: Offset, centre: Offset, reach: Float): Macro? {
    val dx = tap.x - centre.x
    // L'ordonnee descend : le signe s'inverse, comme dans `pointAt`.
    val dy = centre.y - tap.y
    if (hypot(dx, dy) > reach) return null

    val degrees = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
    return Macro.entries.minBy { angleBetween(degrees, it.axisDegrees) }
}

/**
 * Le point qu'une bulle désigne, aux deux tiers du rayon : au sommet, elle semblerait viser
 * la lettre.
 */
fun Rect.macroAnchor(macro: Macro): Offset =
    pointAt(center, minOf(width, height) / 2f * ANCHOR_REACH, macro.axisDegrees)

private const val ANCHOR_REACH = 0.66f

/** L'écart entre deux directions, au plus court : 350° et 10° sont à vingt degrés. */
private fun angleBetween(from: Float, to: Float): Float {
    val ecart = abs(from - to) % FULL_TURN
    return if (ecart > HALF_TURN) FULL_TURN - ecart else ecart
}

private const val FULL_TURN = 360f

private const val HALF_TURN = FULL_TURN / 2f

/**
 * Où se pose la bulle : [offset] depuis le coin du conteneur, [tailX] depuis le bord gauche
 * de la bulle. La pointe est toujours en haut.
 */
internal data class BubbleSpot(val offset: IntOffset, val tailX: Int)

/**
 * La place d'une bulle **entièrement sous la figure** : posée ailleurs, elle recouvrait
 * presque toute la figure (vu sur appareil). Le corps reste dans l'écran, la pointe suit le
 * quartier.
 *
 * @param anchorX l'abscisse du point visé.
 * @param below l'ordonnée sous laquelle la bulle doit tenir.
 * @param tailInset l'écart de la pointe aux angles arrondis.
 */
internal fun bubbleSpot(
    anchorX: Float,
    below: Float,
    bubble: IntSize,
    container: IntSize,
    margin: Int,
    tailInset: Int,
): BubbleSpot {
    val y = (below + margin).toInt().coerceIn(0, (container.height - bubble.height).coerceAtLeast(0))
    val x = (anchorX - bubble.width / 2f).toInt().coerceIn(0, (container.width - bubble.width).coerceAtLeast(0))

    return BubbleSpot(
        offset = IntOffset(x, y),
        // Bornee dans la bulle, hors des angles arrondis.
        tailX = (anchorX - x).toInt().coerceIn(tailInset, (bubble.width - tailInset).coerceAtLeast(tailInset)),
    )
}
