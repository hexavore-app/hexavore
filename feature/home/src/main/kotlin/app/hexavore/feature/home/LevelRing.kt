package app.hexavore.feature.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.component.GrowthArt
import app.hexavore.core.designsystem.component.growthDescription
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Progress

/**
 * Le niveau en anneau dans la barre du haut, aujourd'hui seulement (un niveau au-dessus
 * d'une vieille journée laisserait croire qu'il en parle). Ce qui pousse au centre : le
 * numéro est dans la progression, et dans le libellé. En `primary` : une teinte de macro
 * ferait croire à un septième compteur.
 */
@Composable
internal fun LevelRing(progress: Progress, kind: GrowthKind, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val days = progress.streaks.logging
    val label = stringResource(
        R.string.home_level_a11y,
        progress.level.number,
        pluralStringResource(R.plurals.home_streak_days, days, days),
        growthDescription(kind, progress.stage, progress.vitality),
    )

    // La jauge glisse : le progres se voit arriver.
    val fraction by animateFloatAsState(
        targetValue = progress.level.fraction.coerceIn(0f, 1f),
        animationSpec = tween(NeonTheme.motion.gaugeValueMillis),
        label = "niveau",
    )
    val track = MaterialTheme.colorScheme.outline
    val ink = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            // 48 dp au toucher, 44 dp au dessin.
            .minimumInteractiveComponentSize()
            .size(RingSize)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onOpen)
            // `semantics` et non `clearAndSetSemantics`, qui effacerait l'action de
            // `clickable`.
            .semantics(mergeDescendants = true) { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = Thickness.toPx()
            val inset = stroke / 2f
            val box = Size(size.width - stroke, size.height - stroke)

            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = FULL_TURN,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = box,
                style = Stroke(width = stroke),
            )
            drawArc(
                color = ink,
                // Depuis le haut, dans le sens des aiguilles.
                startAngle = TOP,
                sweepAngle = FULL_TURN * fraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = box,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        GrowthArt(
            kind = kind,
            stage = progress.stage,
            vitality = progress.vitality,
            modifier = Modifier.size(ArtSize),
        )
    }
}

/** La taille des pastilles du calendrier : la barre du haut porte déjà des cibles de ce gabarit. */
private val RingSize: Dp = 44.dp

private val Thickness: Dp = 4.dp

/** Le dessin tient dans l'anneau, sans toucher la jauge. */
private val ArtSize: Dp = 34.dp

private const val FULL_TURN = 360f

/** Midi sur un cadran : `drawArc` compte depuis trois heures. */
private const val TOP = -90f
