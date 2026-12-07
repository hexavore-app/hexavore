package app.hexavore.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.theme.NeonTheme

/**
 * Une bulle qui commente un point de la figure, avec une pointe vers lui.
 *
 * Sans voile : l'appelant la referme sur un appui à côté, et la bulle avale les siens. Elle
 * se pose sous ce qu'elle explique ([bubbleSpot]). La pointe est tracée par le parent,
 * après la mise en page, pour ne pas recomposer la bulle.
 *
 * @param anchorX l'abscisse du point visé, dans le repère de cette bulle.
 * @param below le bas de la figure, sous lequel la bulle se pose.
 */
@Composable
fun AnchoredBubble(anchorX: Float, below: Float, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val fond = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = BUBBLE_ALPHA)
    val densite = LocalDensity.current
    val marge = with(densite) { BubbleMargin.roundToPx() }
    val retrait = with(densite) { (BubbleCorner + TailWidth / 2).roundToPx() }
    val pointe = with(densite) { Offset(TailWidth.toPx(), TailHeight.toPx()) }
    val maxLargeur = with(densite) { BubbleMaxWidth.roundToPx() }

    // Ecrit a la mise en page, lu au trace, sans recomposition.
    var place by remember { mutableStateOf<PlacedBubble?>(null) }

    val apparition = remember { Animatable(0f) }
    // Lue en composition : le bloc d'effet n'est pas composable, et le theme s'y lit.
    val duree = NeonTheme.motion.sheetEnterMillis
    LaunchedEffect(Unit) { apparition.animateTo(1f, tween(duree)) }

    Layout(
        modifier = modifier
            .graphicsLayer { alpha = apparition.value }
            .drawBehind { place?.let { drawTail(it, fond, pointe) } },
        content = {
            Box(
                Modifier
                    .widthIn(max = BubbleMaxWidth)
                    .clip(RoundedCornerShape(BubbleCorner))
                    .background(fond)
                    // Elle avale les appuis, sinon toucher un nom ouvre la macro dessous.
                    .pointerInput(Unit) { detectTapGestures { } },
            ) { content() }
        },
    ) { measurables, constraints ->
        val mesure = measurables.first().measure(
            constraints.copy(minWidth = 0, minHeight = 0, maxWidth = minOf(constraints.maxWidth, maxLargeur)),
        )
        val zone = IntSize(constraints.maxWidth, constraints.maxHeight)
        val spot = bubbleSpot(anchorX, below, IntSize(mesure.width, mesure.height), zone, marge, retrait)

        layout(constraints.maxWidth, constraints.maxHeight) {
            place = PlacedBubble(spot, IntSize(mesure.width, mesure.height))
            mesure.place(spot.offset)
        }
    }
}

/** Où la bulle a fini par se poser, et de quelle taille. Ce qu'il faut pour lui tracer une pointe. */
private data class PlacedBubble(val spot: BubbleSpot, val size: IntSize)

/** La pointe contre le bord et non dessus : le fond translucide ferait une tache au raccord. */
private fun DrawScope.drawTail(place: PlacedBubble, colour: Color, pointe: Offset) {
    val base = (place.spot.offset.x + place.spot.tailX).toFloat()
    val bord = place.spot.offset.y.toFloat()
    val sommet = bord - pointe.y

    drawPath(
        path = Path().apply {
            moveTo(base - pointe.x / 2f, bord)
            lineTo(base + pointe.x / 2f, bord)
            lineTo(base, sommet)
            close()
        },
        color = colour,
    )
}

/** Presque opaque : à 95 %, le restant en calories écrit dessous se lisait à travers. */
private const val BUBBLE_ALPHA = 0.97f

/** Entre le bas de la figure et le corps de la bulle. Plus grand que la pointe, qui vient s'y loger. */
private val BubbleMargin: Dp = 14.dp

private val BubbleCorner: Dp = 16.dp

private val TailWidth: Dp = 18.dp

private val TailHeight: Dp = 9.dp

/** La bulle ne prend pas toute la largeur : une bulle pleine largeur est un bandeau. */
private val BubbleMaxWidth: Dp = 260.dp
