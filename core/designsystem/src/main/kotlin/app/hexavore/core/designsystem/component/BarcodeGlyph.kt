package app.hexavore.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.preview.NeonPreviews
import app.hexavore.core.designsystem.preview.PreviewSurface

/**
 * Un code-barres, tracé : `material-icons-core` n'en a pas, et `material-icons-extended`
 * est trop lourd pour un glyphe. Barres inégales, sinon on lit un menu.
 */
@Composable
fun BarcodeGlyph(contentDescription: String, modifier: Modifier = Modifier, size: Dp = GlyphSize) {
    val ink = LocalContentColor.current

    Canvas(
        modifier = modifier
            .size(size)
            // Le lecteur d'ecran annonce l'action, pas la forme.
            .clearAndSetSemantics { this.contentDescription = contentDescription },
    ) {
        drawBars(ink)
    }
}

private val GlyphSize: Dp = 24.dp

/** Les barres en fractions de la boîte : (départ, largeur). */
private val BARS = listOf(
    0.10f to 0.08f,
    0.24f to 0.05f,
    0.35f to 0.11f,
    0.52f to 0.05f,
    0.63f to 0.08f,
    0.77f to 0.13f,
)

private const val BAR_TOP = 0.15f
private const val BAR_HEIGHT = 0.70f

private fun DrawScope.drawBars(color: Color) {
    BARS.forEach { (start, width) ->
        drawRect(
            color = color,
            topLeft = Offset(size.width * start, size.height * BAR_TOP),
            size = Size(size.width * width, size.height * BAR_HEIGHT),
        )
    }
}

// --- Aperçu -------------------------------------------------------------------

@NeonPreviews
@Composable
private fun BarcodeGlyphPreview() {
    PreviewSurface {
        BarcodeGlyph(contentDescription = "Scanner")
    }
}
