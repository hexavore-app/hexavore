package app.hexavore.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.preview.NeonPreviews
import app.hexavore.core.designsystem.preview.PreviewSurface
import app.hexavore.core.designsystem.theme.Radius
import app.hexavore.core.designsystem.theme.ScrimBackground
import app.hexavore.core.designsystem.theme.ScrimInk
import app.hexavore.core.designsystem.theme.Spacing

/**
 * Un panneau posé sur une image qu'on ne maîtrise pas (aperçu caméra, photo).
 *
 * Une `Surface`, pour que le fond et [LocalContentColor] aillent ensemble : un voile en
 * `Modifier.background()` laisse Material retomber sur du texte noir. Sombre dans les deux
 * thèmes ([ScrimBackground]).
 */
@Composable
fun ScrimSurface(modifier: Modifier = Modifier, shape: Shape = RectangleShape, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = ScrimBackground,
        contentColor = ScrimInk,
        content = content,
    )
}

// --- Aperçus -----------------------------------------------------------------

/** La hauteur du faux aperçu caméra, assez pour que le voile ne remplisse pas la vignette. */
private val PreviewFrameHeight: Dp = 160.dp

@NeonPreviews
@Composable
private fun ScrimSurfacePreview() {
    PreviewSurface {
        // Un aplat blanc, le pire fond que le voile ait a couvrir.
        Box(
            Modifier
                .fillMaxWidth()
                .height(PreviewFrameHeight)
                .background(Color.White),
        ) {
            ScrimSurface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet),
            ) {
                Column(
                    modifier = Modifier.padding(Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Produit inconnu", style = MaterialTheme.typography.titleMedium)
                    NeonButton(text = "Creer cet aliment", onClick = {})
                    TextButton(onClick = {}) { Text("Scanner a nouveau") }
                }
            }
        }
    }
}
