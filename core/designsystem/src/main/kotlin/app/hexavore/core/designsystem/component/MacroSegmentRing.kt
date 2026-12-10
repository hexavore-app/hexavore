package app.hexavore.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.preview.NeonPreviews
import app.hexavore.core.designsystem.preview.PreviewSurface
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.domain.nutrition.Macro

/**
 * Les six macros sur un anneau, un arc chacune : l'hexagone réduit à ce qui reste lisible à
 * 44 dp. Ordre de [macroDialOrder].
 *
 * L'or d'une journée parfaite se pose autour, dans la cellule du calendrier. Une journée
 * sans saisie ne l'appelle pas : six zéros ressembleraient à un jour de jeûne.
 */
@Composable
fun MacroSegmentRing(
    progress: Map<Macro, Float>,
    modifier: Modifier = Modifier,
    diameter: Dp = MacroRingDefaults.CalendarDiameter,
    strokeWidth: Dp = SegmentStrokeWidth,
    contentDescription: String? = null,
    center: @Composable () -> Unit = {},
) {
    val palettes = Macro.entries.associateWith { NeonTheme.macros[it].base }
    val trackColor = MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier
            .size(diameter)
            // Toujours rond : un ovale trahirait une erreur de marges.
            .aspectRatio(1f)
            .let { base ->
                contentDescription
                    ?.let { text -> base.semantics { this.contentDescription = text } }
                    ?: base
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = strokeWidth.toPx()
            // L'ordre du cadran, comme l'hexagone.
            macroDialOrder.forEachIndexed { index, macro ->
                val start = START_ANGLE + index * SEGMENT_SWEEP
                drawSegment(trackColor, start, SEGMENT_SWEEP - SEGMENT_GAP, stroke)
                val filled = (progress[macro] ?: 0f).coerceIn(0f, 1f)
                if (filled > 0f) {
                    drawSegment(palettes.getValue(macro), start, (SEGMENT_SWEEP - SEGMENT_GAP) * filled, stroke)
                }
            }
        }
        center()
    }
}

/** Un arc, sur la géométrie de [MacroRing], décalé d'un demi-trait pour ne pas être rogné. */
private fun DrawScope.drawSegment(color: Color, startAngle: Float, sweep: Float, strokeWidth: Float) {
    drawArc(
        color = color,
        startAngle = startAngle,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f),
        size = Size(size.width - strokeWidth, size.height - strokeWidth),
        style = Stroke(width = strokeWidth),
    )
}

/** Plus fin que l'anneau de l'accueil : six segments à 8 dp se toucheraient. */
private val SegmentStrokeWidth: Dp = 4.dp

private const val START_ANGLE = -90f
private const val SEGMENTS = 6
private const val SEGMENT_SWEEP = 360f / SEGMENTS

/** Le vide entre deux quartiers. Sans lui, les six couleurs formeraient un dégradé. */
private const val SEGMENT_GAP = 6f

// --- Aperçus -----------------------------------------------------------------

@NeonPreviews
@Composable
private fun MacroSegmentRingPreview() {
    PreviewSurface {
        MacroSegmentRing(
            progress = mapOf(
                Macro.CALORIES to 0.9f,
                Macro.PROTEIN to 0.6f,
                Macro.CARBS to 1f,
                Macro.SUGARS to 0.3f,
                Macro.FAT to 0.75f,
                Macro.FIBER to 0.45f,
            ),
        )
    }
}
