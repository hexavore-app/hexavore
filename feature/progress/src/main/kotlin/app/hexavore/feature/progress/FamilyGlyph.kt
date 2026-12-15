package app.hexavore.feature.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.domain.progress.Badge

/**
 * Le signe d'une famille de paliers, tracé sur une grille de 24 : un pouls pour la
 * régularité, un bol pour le volume, l'hexagone pour la justesse, une étoile pour les
 * premières fois. Décoratif : le nom du palier est toujours écrit à côté.
 */
@Composable
internal fun FamilyGlyph(family: Badge.Family, ink: Color, modifier: Modifier = Modifier, size: Dp = GlyphSize) {
    val path = FamilyPaths.getValue(family)
    Canvas(modifier = modifier.size(size)) {
        val unit = this.size.minDimension / GRID
        scale(unit, pivot = Offset.Zero) {
            drawPath(path, ink, style = Stroke(width = STROKE, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** La teinte d'une famille : celle de la macro voisine, l'or pour la justesse. Jamais seule à la distinguer. */
@Composable
@ReadOnlyComposable
internal fun Badge.Family.ink(): Color = when (this) {
    Badge.Family.STREAK -> MaterialTheme.colorScheme.primary
    Badge.Family.VOLUME -> MaterialTheme.colorScheme.secondary
    Badge.Family.PERFECT -> NeonTheme.gold
    Badge.Family.DISCOVERY -> MaterialTheme.colorScheme.tertiary
}

private val FamilyPaths: Map<Badge.Family, Path> = mapOf(
    Badge.Family.STREAK to "M3 12h4l3-8 4 16 3-8h4",
    Badge.Family.VOLUME to "M4 11h16M6 11a6 6 0 0 0 12 0M12 5v3",
    Badge.Family.PERFECT to "M12 3l8 4.6v8.8L12 21l-8-4.6V7.6z",
    Badge.Family.DISCOVERY to "M12 3l2.2 6.8L21 12l-6.8 2.2L12 21l-2.2-6.8L3 12l6.8-2.2z",
).mapValues { (_, data) -> PathParser().parsePathString(data).toPath() }

private const val GRID = 24f

/** Le trait, en unités de la grille : 2 sur 24. */
private const val STROKE = 2f

private val GlyphSize: Dp = 22.dp
