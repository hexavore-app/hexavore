package app.hexavore.core.designsystem.component

import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import app.hexavore.core.designsystem.R
import app.hexavore.core.designsystem.theme.ScrimError
import app.hexavore.core.designsystem.theme.ScrimInk
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.core.designsystem.theme.ViewerBackground
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * La photo d'un plat en plein écran, sur fond sombre dans les deux thèmes. Zoom à deux
 * doigts ou par double appui ; à taille normale, un glissé vertical la ferme.
 *
 * @param origin la vignette touchée, dans la fenêtre : la photo en grandit et y retourne.
 * @param actions les gestes posés sous la photo, en [PhotoViewerAction].
 */
@Composable
fun PhotoViewer(
    path: String,
    contentDescription: String,
    onDismiss: () -> Unit,
    revision: Int = 0,
    origin: Rect? = null,
    actions: @Composable RowScope.() -> Unit,
) {
    val opening = rememberPhotoOpening(origin, onDismiss)
    Dialog(
        onDismissRequest = opening::close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // La fenetre ne joue pas son propre fondu : la photo part de sa vignette.
        EdgeToEdgeDialogWindow(windowAnimated = origin == null)
        CompositionLocalProvider(LocalContentColor provides ScrimInk) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind { drawRect(ViewerBackground, alpha = opening.open.value) },
            ) {
                Box(Modifier.fillMaxSize().graphicsLayer { opening.pose(this) }) {
                    ZoomablePhoto(path, contentDescription, revision, onDismiss)
                }

                IconButton(
                    onClick = opening::close,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .graphicsLayer { alpha = opening.open.value }
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End),
                        )
                        .padding(Spacing.sm),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.ds_photo_viewer_close))
                }

                ScrimSurface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .graphicsLayer { alpha = opening.open.value },
                ) {
                    Row(
                        modifier = Modifier
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                                ),
                            )
                            .padding(vertical = Spacing.sm),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        content = actions,
                    )
                }
            }
        }
    }
}

/**
 * La fenêtre de la boîte s'étend sous les barres et dans l'encoche, sinon une bande grise
 * reste en haut et les gestes débordent en bas. Le contenu se garde lui-même des barres
 * (`WindowInsets.safeDrawing`). Les icônes des barres passent en clair sur un fond sombre :
 * celui de la visionneuse l'est dans les deux thèmes.
 */
@Composable
internal fun EdgeToEdgeDialogWindow(darkBackground: Boolean = true, windowAnimated: Boolean = true) {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    SideEffect {
        if (!windowAnimated) window.setWindowAnimations(0)
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Une boite se cale par defaut entre les barres : sans ceci, elle descend de la
            // hauteur de la barre d'etat et deborde d'autant en bas.
            window.attributes = window.attributes.apply {
                fitInsetsTypes = 0
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
        }
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !darkBackground
            isAppearanceLightNavigationBars = !darkBackground
        }
    }
}

/** Un geste sous la photo : son signe au-dessus de son mot, et le doigt sur toute la case. */
@Composable
fun RowScope.PhotoViewerAction(
    label: String,
    onClick: () -> Unit,
    destructive: Boolean = false,
    glyph: @Composable () -> Unit,
) {
    // Le rouge accompagne un mot : la couleur ne travaille jamais seule.
    val ink = if (destructive) ScrimError else ScrimInk

    CompositionLocalProvider(LocalContentColor provides ink) {
        Column(
            modifier = Modifier
                .weight(1f)
                .sizeIn(minHeight = ActionMinHeight)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            glyph()
            Text(text = label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        }
    }
}

/**
 * Le zoom ne déplace l'image que grossie, et le glissé de fermeture n'existe qu'à taille
 * normale : les deux gestes ne se disputent jamais le même doigt.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ZoomablePhoto(path: String, contentDescription: String, revision: Int, onDismiss: () -> Unit) {
    var scale by remember { mutableFloatStateOf(MIN_SCALE) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val transform = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(MIN_SCALE, MAX_SCALE)
        offset = boundedOffset(offset + panChange, size, scale)
    }
    val dragState = rememberDraggableState { delta -> scope.launch { drag.snapTo(drag.value + delta) } }

    DishPhoto(
        path = path,
        contentDescription = contentDescription,
        revision = revision,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { tap ->
                        if (scale > MIN_SCALE) {
                            scale = MIN_SCALE
                            offset = Offset.Zero
                        } else {
                            // Le point touche reste sous le doigt.
                            val centre = Offset(size.width / 2f, size.height / 2f)
                            scale = DOUBLE_TAP_SCALE
                            offset = boundedOffset((centre - tap) * (DOUBLE_TAP_SCALE - 1f), size, DOUBLE_TAP_SCALE)
                        }
                    },
                )
            }
            .transformable(transform, canPan = { scale > MIN_SCALE })
            .draggable(
                state = dragState,
                orientation = Orientation.Vertical,
                enabled = scale == MIN_SCALE,
                onDragStopped = { velocity ->
                    if (dismisses(drag.value, size.height, velocity)) onDismiss() else drag.animateTo(0f)
                },
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y + drag.value
                alpha = 1f - (abs(drag.value) / size.height.coerceAtLeast(1)).coerceIn(0f, MAX_FADE)
            },
    )
}

/** Le décalage, borné pour que l'image grossie ne laisse jamais voir le fond sur un bord. */
internal fun boundedOffset(candidate: Offset, size: IntSize, scale: Float): Offset {
    if (scale <= MIN_SCALE) return Offset.Zero
    val maxX = size.width * (scale - 1f) / 2f
    val maxY = size.height * (scale - 1f) / 2f
    return Offset(candidate.x.coerceIn(-maxX, maxX), candidate.y.coerceIn(-maxY, maxY))
}

/** Un glissé ferme la photo s'il est allé loin, ou s'il était franc. */
internal fun dismisses(dragged: Float, height: Int, velocity: Float): Boolean =
    abs(dragged) > height * DISMISS_FRACTION || abs(velocity) > DISMISS_VELOCITY

private const val MIN_SCALE = 1f
private const val MAX_SCALE = 4f
private const val DOUBLE_TAP_SCALE = 2.5f

/** Un quart de la hauteur, ou un geste franc : en deçà, la photo revient en place. */
private const val DISMISS_FRACTION = 0.25f
private const val DISMISS_VELOCITY = 2000f
private const val MAX_FADE = 0.6f

/** La hauteur d'une cible de doigt. */
private val ActionMinHeight: Dp = 64.dp
