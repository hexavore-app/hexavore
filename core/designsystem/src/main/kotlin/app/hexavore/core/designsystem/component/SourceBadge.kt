package app.hexavore.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.R
import app.hexavore.core.designsystem.preview.NeonPreviews
import app.hexavore.core.designsystem.preview.PreviewSurface
import app.hexavore.core.designsystem.theme.Radius
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.diary.EntrySource

/**
 * L'étiquette d'origine d'un plat, posée une fois en tête du plat.
 *
 * Un contenu **proposé** par un modèle se distingue par la forme (contour en pointillés,
 * glyphe en vague), jamais par une couleur : les six teintes ont chacune un sens, et une
 * couleur ne renseigne jamais seule.
 */
@Composable
fun SourceBadge(source: EntrySource, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val shape = RoundedCornerShape(Radius.field)
    val label = stringResource(source.labelRes)
    val description = if (source.proposed) stringResource(R.string.ds_source_proposed_a11y, label) else label

    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, shape)
            .drawBehind { drawBadgeOutline(ink, source.proposed) }
            .padding(horizontal = Spacing.sm, vertical = Spacing.xs)
            // Un seul nœud.
            .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (source.proposed) {
            Canvas(Modifier.size(GlyphSize)) { drawWave(ink) }
        }
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = ink)
    }
}

private val GlyphSize: Dp = 16.dp
private val BorderWidth: Dp = 1.5.dp

// En dp : en pixels, les tirets disparaissaient sur un ecran dense.
private val DashOn: Dp = 3.dp
private val DashOff: Dp = 2.dp

private const val SOLID_BORDER_ALPHA = 0.4f

private fun DrawScope.drawBadgeOutline(color: Color, proposed: Boolean) {
    val stroke = BorderWidth.toPx()
    // Le trait est centre sur le chemin : l'encart evite qu'il soit rogne.
    val inset = stroke / 2f

    drawRoundRect(
        color = if (proposed) color else color.copy(alpha = SOLID_BORDER_ALPHA),
        topLeft = Offset(inset, inset),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(Radius.field.toPx()),
        style = Stroke(
            width = stroke,
            pathEffect = if (proposed) PathEffect.dashPathEffect(floatArrayOf(DashOn.toPx(), DashOff.toPx())) else null,
        ),
    )
}

// En fraction de la boîte, pour suivre la taille du texte.
private const val WAVE_QUARTER = 0.25f
private const val WAVE_HALF = 0.5f
private const val WAVE_THREE_QUARTERS = 0.75f
private const val WAVE_AMPLITUDE_RATIO = 0.5f
private const val WAVE_STROKE_RATIO = 0.12f

/** Le glyphe en vague, tracé, net à 200 % de police. */
private fun DrawScope.drawWave(color: Color) {
    val width = size.width
    val middle = size.height * WAVE_HALF
    val amplitude = size.height * WAVE_AMPLITUDE_RATIO

    val path = Path().apply {
        moveTo(0f, middle)
        cubicTo(
            width * WAVE_QUARTER,
            middle - amplitude,
            width * WAVE_QUARTER,
            middle + amplitude,
            width * WAVE_HALF,
            middle,
        )
        cubicTo(
            width * WAVE_THREE_QUARTERS,
            middle - amplitude,
            width * WAVE_THREE_QUARTERS,
            middle + amplitude,
            width,
            middle,
        )
    }

    drawPath(path = path, color = color, style = Stroke(width = width * WAVE_STROKE_RATIO, cap = StrokeCap.Round))
}

private val EntrySource.labelRes: Int
    get() = when (this) {
        EntrySource.MANUAL -> R.string.ds_source_manual
        EntrySource.BARCODE -> R.string.ds_source_barcode
        EntrySource.PHOTO_AI -> R.string.ds_source_photo
        EntrySource.TEXT_AI -> R.string.ds_source_text
        EntrySource.FAVORITE -> R.string.ds_source_favorite
    }

// --- Aperçus -----------------------------------------------------------------

@NeonPreviews
@Composable
private fun SourceBadgePreview() {
    PreviewSurface {
        EntrySource.entries.forEach { source -> SourceBadge(source = source) }
    }
}
