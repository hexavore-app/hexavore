package app.hexavore.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Les tracés propres à la girouette, à l'encre du contenu comme les autres glyphes. Muets : la
// page les cache au lecteur d'écran, son titre dit tout.

/** Deux cartes en éventail : le joker. */
@Composable
internal fun JokerGlyph(modifier: Modifier) {
    val ink = LocalContentColor.current
    Canvas(modifier) { drawCards(ink) }
}

private fun DrawScope.drawCards(ink: Color) {
    val stroke = Stroke(width = size.minDimension * STROKE_FRACTION)
    val card = Size(size.width * CARD_WIDTH, size.height * CARD_HEIGHT)
    val corner = CornerRadius(size.minDimension * CARD_CORNER)
    listOf(-CARD_TILT to CARD_LEFT, CARD_TILT to CARD_RIGHT).forEach { (tilt, left) ->
        val topLeft = Offset(size.width * left, size.height * CARD_TOP)
        withTransform({ rotate(tilt, pivot = Offset(topLeft.x + card.width / 2, topLeft.y + card.height)) }) {
            drawRoundRect(ink, topLeft, card, corner, style = stroke)
        }
    }
    // Une étoile pleine sur la carte de devant.
    val centre = Offset(size.width * STAR_X, size.height * STAR_Y)
    drawPath(star(centre, size.minDimension * STAR_RADIUS), ink)
}

private fun star(centre: Offset, radius: Float): Path = Path().apply {
    repeat(STAR_POINTS * 2) { index ->
        val r = if (index % 2 == 0) radius else radius * STAR_INNER
        val angle = STAR_START + index * PI.toFloat() / STAR_POINTS
        val point = Offset(centre.x + r * cos(angle), centre.y + r * sin(angle))
        if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
    }
    close()
}

/** Deux téléphones et la flèche de l'un à l'autre : changer d'appareil. */
@Composable
internal fun PhonesGlyph(modifier: Modifier) {
    val ink = LocalContentColor.current
    Canvas(modifier) { drawPhones(ink) }
}

private fun DrawScope.drawPhones(ink: Color) {
    val stroke = Stroke(width = size.minDimension * STROKE_FRACTION)
    val phone = Size(size.width * PHONE_WIDTH, size.height * PHONE_HEIGHT)
    val corner = CornerRadius(size.minDimension * PHONE_CORNER)
    listOf(PHONE_LEFT, 1f - PHONE_LEFT - PHONE_WIDTH).forEach { left ->
        drawRoundRect(ink, Offset(size.width * left, size.height * PHONE_TOP), phone, corner, style = stroke)
    }
    val y = size.height * ARROW_Y
    val from = size.width * (PHONE_LEFT + PHONE_WIDTH + ARROW_GAP)
    val to = size.width * (1f - PHONE_LEFT - PHONE_WIDTH - ARROW_GAP)
    val head = size.minDimension * ARROW_HEAD
    drawLine(ink, Offset(from, y), Offset(to, y), stroke.width)
    drawLine(ink, Offset(to - head, y - head), Offset(to, y), stroke.width)
    drawLine(ink, Offset(to - head, y + head), Offset(to, y), stroke.width)
}

private const val STROKE_FRACTION = 0.07f
private const val CARD_WIDTH = 0.42f
private const val CARD_HEIGHT = 0.6f
private const val CARD_TOP = 0.16f
private const val CARD_LEFT = 0.18f
private const val CARD_RIGHT = 0.40f
private const val CARD_TILT = 12f
private const val CARD_CORNER = 0.06f
private const val STAR_X = 0.61f
private const val STAR_Y = 0.46f
private const val STAR_RADIUS = 0.11f
private const val STAR_INNER = 0.45f
private const val STAR_POINTS = 5
private const val PHONE_WIDTH = 0.26f
private const val PHONE_HEIGHT = 0.5f
private const val PHONE_TOP = 0.25f
private const val PHONE_LEFT = 0.08f
private const val PHONE_CORNER = 0.05f
private const val ARROW_Y = 0.5f
private const val ARROW_GAP = 0.06f
private const val ARROW_HEAD = 0.06f

/** La première pointe de l'étoile, en haut. */
private const val STAR_START = (-PI / 2).toFloat()
