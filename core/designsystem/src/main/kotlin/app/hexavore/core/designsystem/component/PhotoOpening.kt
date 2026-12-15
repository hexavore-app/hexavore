package app.hexavore.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import app.hexavore.core.designsystem.theme.Motion
import app.hexavore.core.designsystem.theme.NeonTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * La photo qui grandit depuis sa vignette jusqu'au plein écran, et y retourne à la
 * fermeture. Sans vignette, ou sans animation, elle est là tout de suite et part de même.
 */
@Stable
class PhotoOpening internal constructor(
    private val origin: Rect?,
    private val millis: Int,
    private val scope: CoroutineScope,
    private val dismiss: () -> Unit,
) {
    internal val open = Animatable(if (origin != null && millis > 0) 0f else 1f)
    private var closing = false

    internal suspend fun play() {
        open.animateTo(1f, tween(millis, easing = Motion.DecelerateEasing))
    }

    /** La photo retourne à sa vignette, puis la visionneuse se ferme. */
    fun close() {
        if (origin == null || millis == 0) return dismiss()
        if (closing) return
        closing = true
        scope.launch {
            open.animateTo(0f, tween(millis, easing = FastOutSlowInEasing))
            dismiss()
        }
    }

    internal fun pose(layer: GraphicsLayerScope) {
        val from = origin ?: return
        val pose = PhotoPose.at(open.value, from, layer.size)
        layer.scaleX = pose.scale
        layer.scaleY = pose.scale
        layer.translationX = pose.shift.x
        layer.translationY = pose.shift.y
    }
}

/** La photo au temps [t] : sa taille et son décalage depuis le centre de l'écran. */
internal data class PhotoPose(val scale: Float, val shift: Offset) {
    companion object {
        /**
         * À 0, la photo, ajustée à la largeur de l'écran, couvre la largeur de la vignette
         * et se centre sur elle ; à 1, elle est en plein écran.
         */
        fun at(t: Float, origin: Rect, screen: Size): PhotoPose {
            val rest = 1f - t.coerceIn(0f, 1f)
            if (screen.width <= 0f || rest == 0f) return PhotoPose(1f, Offset.Zero)
            val start = origin.width / screen.width
            val centre = Offset(screen.width / 2f, screen.height / 2f)
            return PhotoPose(scale = 1f - (1f - start) * rest, shift = (origin.center - centre) * rest)
        }
    }
}

@Composable
internal fun rememberPhotoOpening(origin: Rect?, onDismiss: () -> Unit): PhotoOpening {
    val millis = NeonTheme.motion.photoOpenMillis
    val scope = rememberCoroutineScope()
    val dismiss by rememberUpdatedState(onDismiss)
    val opening = remember { PhotoOpening(origin, millis, scope) { dismiss() } }
    LaunchedEffect(opening) { opening.play() }
    return opening
}
