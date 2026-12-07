package app.hexavore.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.preview.NeonPreviews
import app.hexavore.core.designsystem.preview.PreviewSurface

/**
 * Une courbe ponctuée de mesures, tracée comme [BarcodeGlyph]. Elle descend parce que c'est
 * la pente la plus lisible à cette taille, pas par jugement.
 */
@Composable
fun TrendGlyph(contentDescription: String, modifier: Modifier = Modifier, size: Dp = GlyphSize) {
    val ink = LocalContentColor.current

    Canvas(
        modifier = modifier
            .size(size)
            // Le lecteur d'ecran annonce l'action, pas la forme.
            .clearAndSetSemantics { this.contentDescription = contentDescription },
    ) {
        drawTrend(ink)
    }
}

private val GlyphSize: Dp = 24.dp

/**
 * Les sommets en fractions de la boîte. Le troisième remonte : c'est le rebond qui dit
 * « mesures ».
 */
private val VERTICES = listOf(
    0.12f to 0.26f,
    0.38f to 0.52f,
    0.60f to 0.40f,
    0.88f to 0.76f,
)

private const val LINE_WIDTH_FRACTION = 0.085f
private const val DOT_RADIUS_FRACTION = 0.085f

private fun DrawScope.drawTrend(color: Color) {
    val points = VERTICES.map { (x, y) -> Offset(size.width * x, size.height * y) }

    points.zipWithNext { from, to ->
        drawLine(
            color = color,
            start = from,
            end = to,
            strokeWidth = size.minDimension * LINE_WIDTH_FRACTION,
            cap = StrokeCap.Round,
        )
    }
    // Les sommets, evides : pleins, ils epaississent la ligne au lieu de la ponctuer.
    points.forEach { point ->
        drawCircle(
            color = color,
            radius = size.minDimension * DOT_RADIUS_FRACTION,
            center = point,
            style = Stroke(width = size.minDimension * LINE_WIDTH_FRACTION),
        )
    }
}

// --- Aperçu -------------------------------------------------------------------

@NeonPreviews
@Composable
private fun TrendGlyphPreview() {
    PreviewSurface {
        TrendGlyph(contentDescription = "Journal de poids")
    }
}
