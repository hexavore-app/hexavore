package app.hexavore.feature.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.component.GaugeSparks
import app.hexavore.core.designsystem.component.GaugeStyle
import app.hexavore.core.designsystem.component.GaugeTrack
import app.hexavore.core.designsystem.component.GrowthArt
import app.hexavore.core.designsystem.component.gaugeSparks
import app.hexavore.core.designsystem.component.growthDescription
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.domain.progress.Growth
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Progress

/**
 * Le niveau en anneau dans la barre du haut, aujourd'hui seulement (un niveau au-dessus
 * d'une vieille journée laisserait croire qu'il en parle). Ce qui pousse au centre : le
 * numéro est dans la progression, et dans le libellé. En `primary` : une teinte de macro
 * ferait croire à un septième compteur.
 *
 * Un gain de points se joue avec le halo ([RingMotion]) : la jauge avance, des étincelles
 * partent de sa pointe, et l'anneau éclate quand un niveau passe. Jusque-là, il montre le
 * niveau d'avant.
 */
@Composable
internal fun LevelRing(
    progress: Progress,
    kind: GrowthKind,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    ring: RingMotion = remember { RingMotion() },
    gain: PointsGain? = null,
) {
    val level = ring.level(progress.level, gain)
    val stage = Growth.stageOf(level)
    val days = progress.streaks.logging
    val label = stringResource(
        R.string.home_level_a11y,
        level.number,
        pluralStringResource(R.plurals.home_streak_days, days, days),
        growthDescription(kind, stage, progress.vitality),
    )

    // Hors gain, la jauge glisse encore : le progres se voit arriver.
    val rest by animateFloatAsState(
        targetValue = progress.level.fraction.coerceIn(0f, 1f),
        animationSpec = tween(NeonTheme.motion.gaugeValueMillis),
        label = "niveau",
    )
    val track = MaterialTheme.colorScheme.outline
    val ink = MaterialTheme.colorScheme.primary
    val measurer = rememberTextMeasurer()
    val chipStyle = MaterialTheme.typography.labelLarge.copy(color = ink, fontWeight = FontWeight.Bold)
    val chip = remember(ring.streak, chipStyle) { ring.streak?.let { measurer.measure(it.toString(), chipStyle) } }

    Box(
        modifier = modifier
            // 48 dp au toucher, 44 dp au dessin.
            .minimumInteractiveComponentSize()
            .size(RingSize)
            .onGloballyPositioned {
                ring.center = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f)
            }
            // Avant le rognage : les etincelles sortent de l'anneau.
            .gaugeSparks(ring.gauge, RingStyle, ink, core = MaterialTheme.colorScheme.onSurface)
            .streakChip(ring, chip, ink)
            .graphicsLayer {
                val swell = GaugeSparks.burstScale(ring.gauge.burst.value)
                scaleX = swell
                scaleY = swell
            }
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onOpen)
            // `semantics` et non `clearAndSetSemantics`, qui effacerait l'action de
            // `clickable`.
            .semantics(mergeDescendants = true) { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        GaugeTrack(fraction = ring.fraction(rest, gain), style = RingStyle, track = track, ink = ink)
        GrowthArt(
            kind = kind,
            stage = stage,
            vitality = progress.vitality,
            modifier = Modifier.size(ArtSize),
            vigour = ring.vigour(gain),
        )
    }
}

/** La taille des pastilles du calendrier : la barre du haut porte déjà des cibles de ce gabarit. */
private val RingSize: Dp = 44.dp

/** Le trait de l'anneau, et ses étincelles, à la taille de la barre du haut. */
private val RingStyle = GaugeStyle(thickness = 4.dp, sparkReach = 18.dp, sparkRadius = 2.dp, tipRadius = 6.dp)

/** Le dessin tient dans l'anneau, sans toucher la jauge. */
private val ArtSize: Dp = 34.dp
