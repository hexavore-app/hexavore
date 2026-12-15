package app.hexavore.feature.weight

import android.text.format.DateFormat
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.component.Haptics
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.usecase.TrendPoint
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Où poser la bulle : à droite de la ligne, ou à gauche quand elle déborderait. */
internal object ScrubPlacement {
    fun bubbleLeft(lineX: Int, bubbleWidth: Int, chartWidth: Int, gap: Int): Int {
        val right = lineX + gap
        val left = lineX - gap - bubbleWidth
        val chosen = if (right + bubbleWidth <= chartWidth) right else left
        return chosen.coerceIn(0, (chartWidth - bubbleWidth).coerceAtLeast(0))
    }
}

/**
 * Les gestes de la courbe. Un appui désigne la pesée la plus proche (un second appui sur la
 * même la retire) ; un appui long puis glisser fait suivre le doigt, en s'accrochant à
 * chaque pesée avec une vibration légère.
 */
internal fun Modifier.scrubbing(
    key: Any,
    nearest: (fraction: Float) -> Int?,
    selected: () -> Int?,
    onSelect: (Int?) -> Unit,
    haptics: Haptics,
): Modifier = pointerInput(key) {
    detectTapGestures { at ->
        val index = nearest(at.x / size.width)
        onSelect(if (index == selected()) null else index)
    }
}.pointerInput(key) {
    detectDragGesturesAfterLongPress(
        onDragStart = { at ->
            onSelect(nearest(at.x / size.width))
            haptics.tick()
        },
        onDrag = { change, _ ->
            change.consume()
            val index = nearest(change.position.x / size.width)
            if (index != selected()) {
                onSelect(index)
                haptics.tick()
            }
        },
    )
}

/** Ce que la bulle écrit d'une pesée, et ce que le lecteur d'écran en dit. */
@Composable
internal fun pointLabel(point: TrendPoint, units: UnitSystem, trendShown: Boolean): PointLabel {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val long = remember(locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale)
    }
    val date = long.format(point.date)
    val weight = weightLabel(point.weightKg, units)
    val trend = weightLabel(point.trendKg, units)
    return PointLabel(
        date = date,
        weight = weight,
        trend = if (trendShown) stringResource(R.string.weight_scrub_trend, trend) else null,
        spoken = spokenWeighing(point, units),
    )
}

internal data class PointLabel(val date: String, val weight: String, val trend: String?, val spoken: String)

/**
 * La bulle de la pesée choisie, en haut de la courbe, à côté de sa ligne : date, poids en
 * gros, tendance. Dessinée seulement : chaque pesée est déjà un élément pour le lecteur
 * d'écran.
 */
@Composable
internal fun ScrubBubble(label: PointLabel, lineFraction: Float, modifier: Modifier = Modifier) {
    Layout(
        modifier = modifier,
        content = {
            Surface(
                shape = RoundedCornerShape(BubbleCorner),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.testTag(WeightTestTags.SCRUB_BUBBLE).clearAndSetSemantics { },
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(BubbleLineGap),
                ) {
                    Text(
                        text = label.date,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(text = label.weight, style = MaterialTheme.typography.titleLarge)
                    label.trend?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val bubble = measurables.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val gap = BubbleGap.roundToPx()
            val lineX = (lineFraction * constraints.maxWidth).roundToInt()
            bubble.place(ScrubPlacement.bubbleLeft(lineX, bubble.width, constraints.maxWidth, gap), gap)
        }
    }
}

/**
 * Chaque pesée, un élément pour le lecteur d'écran, posé sur son point et lu dans l'ordre
 * des dates : on parcourt la courbe au balayage.
 */
@Composable
internal fun PointTargets(
    points: List<TrendPoint>,
    position: (TrendPoint) -> IntOffset,
    labels: List<String>,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.semantics { isTraversalGroup = true }) {
        val half = TargetSize / 2
        points.forEachIndexed { index, point ->
            Box(
                modifier = Modifier
                    .offset { position(point) - IntOffset(half.roundToPx(), half.roundToPx()) }
                    .size(TargetSize)
                    .testTag(WeightTestTags.point(point.date))
                    .semantics {
                        contentDescription = labels[index]
                        traversalIndex = index.toFloat()
                    },
            )
        }
    }
}

private val BubbleCorner: Dp = 14.dp
private val BubbleGap: Dp = 8.dp
private val BubbleLineGap: Dp = 2.dp

/** Assez pour qu'un toucher d'exploration tombe dessus, sans couvrir la voisine. */
private val TargetSize: Dp = 12.dp
