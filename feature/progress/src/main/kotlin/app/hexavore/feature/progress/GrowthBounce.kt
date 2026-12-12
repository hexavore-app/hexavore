package app.hexavore.feature.progress

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.domain.progress.GrowthKind
import kotlinx.coroutines.launch

/**
 * Une pose du rebond : l'étirement, l'inclinaison en degrés, et l'éclat de l'étincelle
 * (0 : éteinte, 1 : pleine).
 */
internal data class BouncePose(
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotation: Float = 0f,
    val glint: Float = 0f,
) {
    companion object {
        val REST = BouncePose()
    }
}

/**
 * Les poses clés de chaque rebond, sur le temps de 0 à 1. L'arbre fait **ressort** : il
 * s'écrase, s'étire, puis se pose. Le cristal **frissonne** sur sa base, et une étincelle
 * brille à sa pointe. Tous deux partent du repos et y reviennent.
 */
internal object GrowthBounce {
    private val SPRING = listOf(
        0f to BouncePose.REST,
        0.2f to BouncePose(scaleX = 1.1f, scaleY = 0.86f),
        0.45f to BouncePose(scaleX = 0.94f, scaleY = 1.1f),
        0.7f to BouncePose(scaleX = 1.03f, scaleY = 0.97f),
        1f to BouncePose.REST,
    )

    private val SHIVER = listOf(
        0f to BouncePose.REST,
        0.2f to BouncePose(rotation = -5f, glint = 0.6f),
        0.4f to BouncePose(rotation = 4f, glint = 1f),
        0.6f to BouncePose(rotation = -2.5f, glint = 0.5f),
        0.8f to BouncePose(rotation = 1f, glint = 0.15f),
        1f to BouncePose.REST,
    )

    /** Le rebond part de la base du dessin, au milieu : ce qui pousse tient au sol. */
    val BASE = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 1f)

    /** L'étincelle du cristal, à sa pointe : position et rayon, en fractions du dessin. */
    const val GLINT_X = 0.5f
    const val GLINT_Y = 0.12f
    const val GLINT_RADIUS = 0.09f

    /** La pose de [kind] à l'instant [t], interpolée entre deux poses clés. */
    fun pose(kind: GrowthKind, t: Float): BouncePose {
        val keys = when (kind) {
            GrowthKind.PLANT -> SPRING
            GrowthKind.CRYSTAL -> SHIVER
        }
        val at = t.coerceIn(0f, 1f)
        val next = keys.indexOfFirst { it.first >= at }.coerceAtLeast(1)
        val (t0, from) = keys[next - 1]
        val (t1, to) = keys[next]
        val f = if (t1 == t0) 1f else (at - t0) / (t1 - t0)
        return BouncePose(
            scaleX = lerp(from.scaleX, to.scaleX, f),
            scaleY = lerp(from.scaleY, to.scaleY, f),
            rotation = lerp(from.rotation, to.rotation, f),
            glint = lerp(from.glint, to.glint, f),
        )
    }

    private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f
}

/**
 * Toucher ce qui pousse le fait rebondir, depuis sa base. Un nouveau toucher relance le
 * rebond du début. Quand l'appareil coupe les animations, le dessin n'est pas touchable :
 * un geste qui ne fait rien n'a pas à s'annoncer.
 */
internal fun Modifier.growthBounce(kind: GrowthKind): Modifier = composed {
    val duration = NeonTheme.motion.growthBounceMillis
    if (duration == 0) return@composed this

    val time = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val label = stringResource(R.string.progress_growth_bounce)
    val glintColor = NeonTheme.macros.calories.base

    // La pose se lit au dessin, pas à la composition : le rebond ne recompose rien.
    this
        .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.Button,
            onClickLabel = label,
        ) {
            scope.launch {
                time.snapTo(0f)
                time.animateTo(1f, tween(durationMillis = duration, easing = LinearEasing))
            }
        }
        .graphicsLayer {
            val pose = GrowthBounce.pose(kind, time.value)
            transformOrigin = GrowthBounce.BASE
            scaleX = pose.scaleX
            scaleY = pose.scaleY
            rotationZ = pose.rotation
        }
        .drawWithContent {
            drawContent()
            val glint = GrowthBounce.pose(kind, time.value).glint
            if (glint > 0f) {
                val center = Offset(size.width * GrowthBounce.GLINT_X, size.height * GrowthBounce.GLINT_Y)
                val radius = size.minDimension * GrowthBounce.GLINT_RADIUS
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to glintColor,
                        1f to glintColor.copy(alpha = 0f),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                    alpha = glint,
                )
            }
        }
}
