package app.hexavore.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Le flocon du joker : six branches depuis [centre]. Le même partout où un joker se montre,
 * dans le calendrier comme dans la progression, pour qu'on le reconnaisse.
 */
fun DrawScope.drawSnowflake(ink: Color, centre: Offset, arm: Float, stroke: Float, alpha: Float = 1f) {
    repeat(SNOWFLAKE_ARMS) { index ->
        val angle = index * PI.toFloat() / SNOWFLAKE_ARMS * 2f
        val tip = centre + Offset(cos(angle) * arm, sin(angle) * arm)
        drawLine(ink, centre, tip, stroke, StrokeCap.Round, alpha = alpha)
    }
}

private const val SNOWFLAKE_ARMS = 6
