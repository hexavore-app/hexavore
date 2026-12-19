package app.hexavore.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.theme.Spacing

/**
 * Pendant une analyse, l'écran s'efface derrière un voile gris et l'attente prend le centre,
 * l'hexagone en grand. Le voile avale les gestes : rien dessous ne répond avant la fin.
 * [content] vient sous l'hexagone (la phrase, l'annulation).
 */
@Composable
fun AnalysisVeil(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    // Le voile n'est pas une surface : sans cette couleur, le texte reste noir sur le gris.
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(VeilColour)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent().changes.forEach { it.consume() }
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md, Alignment.CenterVertically),
        ) {
            AnalysisHexagon(size = VeilHexagon)
            content()
        }
    }
}

private val VeilColour = Color.Black.copy(alpha = 0.6f)
private val VeilHexagon: Dp = 160.dp
