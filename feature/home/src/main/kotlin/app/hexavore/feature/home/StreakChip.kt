package app.hexavore.feature.home

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** La pastille de série au temps [t] du premier tronçon : son éclat, et ce qu'il reste à monter. */
internal data class ChipPose(val alpha: Float, val below: Float)

internal object StreakChipMotion {
    fun pose(t: Float): ChipPose {
        val at = t.coerceIn(0f, 1f)
        return ChipPose(alpha = sin(PI.toFloat() * at), below = (1f - at) * (1f - at))
    }
}

/**
 * La série qui vient de monter, en pastille sous l'anneau : elle monte en s'allumant, puis
 * s'éteint, le temps que la jauge avance. Dessinée seulement : le libellé de l'anneau dit
 * déjà la série.
 */
internal fun Modifier.streakChip(ring: RingMotion, text: TextLayoutResult?, ink: Color): Modifier = drawBehind {
    if (text == null || ring.streak == null || ring.gauge.points == null) return@drawBehind
    val pose = StreakChipMotion.pose(ring.gauge.legProgress)
    if (pose.alpha <= 0f) return@drawBehind
    val padX = ChipPaddingX.toPx()
    val padY = ChipPaddingY.toPx()
    val chip = Size(text.size.width + 2 * padX, text.size.height + 2 * padY)
    val top = size.height + ChipGap.toPx() + ChipTravel.toPx() * pose.below
    val topLeft = Offset((size.width - chip.width) / 2f, top)
    drawRoundRect(ink, topLeft, chip, CornerRadius(chip.height / 2f), alpha = pose.alpha * CHIP_FILL_ALPHA)
    drawText(text, topLeft = Offset(topLeft.x + padX, topLeft.y + padY), alpha = pose.alpha)
}

private val ChipPaddingX: Dp = 8.dp
private val ChipPaddingY: Dp = 2.dp
private val ChipGap: Dp = 2.dp
private val ChipTravel: Dp = 10.dp
private const val CHIP_FILL_ALPHA = 0.2f
