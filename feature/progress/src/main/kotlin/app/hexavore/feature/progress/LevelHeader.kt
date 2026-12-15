package app.hexavore.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.component.GaugeSparks
import app.hexavore.core.designsystem.component.GaugeStyle
import app.hexavore.core.designsystem.component.GaugeTrack
import app.hexavore.core.designsystem.component.GrowthArt
import app.hexavore.core.designsystem.component.gaugeSparks
import app.hexavore.core.designsystem.component.growthDescription
import app.hexavore.core.designsystem.component.growthStageName
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.progress.Growth
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Level
import app.hexavore.domain.progress.Progress
import app.hexavore.domain.progress.Vitality

/**
 * En tête de la progression : le niveau en anneau autour de ce qui pousse, ses points, et la
 * prochaine étape. Tant qu'une récompense se joue, l'anneau et les nombres montrent où en
 * est la jauge, pas encore l'arrivée.
 */
@Composable
internal fun LevelHeader(progress: Progress, kind: GrowthKind, gain: ClaimGain?, motion: ClaimMotion) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // L'etape suit le niveau montre : le dessin ne grandit qu'une fois le seuil passe.
        val level = motion.gauge.level(progress.level, gain?.from)
        val stage = Growth.stageOf(level)
        LevelRing(progress, stage, kind, gain, motion)
        LevelLines(level = level, stage = stage, progress = progress, kind = kind)
    }
}

/** L'anneau et ce qui pousse dedans ; il gonfle quand un niveau passe. */
@Composable
private fun LevelRing(progress: Progress, stage: Int, kind: GrowthKind, gain: ClaimGain?, motion: ClaimMotion) {
    val description = growthDescription(kind, stage, progress.vitality)
    val ink = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .size(RingSize)
            .onGloballyPositioned {
                motion.ringCentre = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f)
            }
            // Avant l'eclat : les etincelles sortent de l'anneau.
            .gaugeSparks(motion.gauge, RingStyle, ink, core = MaterialTheme.colorScheme.onSurface)
            .graphicsLayer {
                val swell = GaugeSparks.burstScale(motion.gauge.burst.value)
                scaleX = swell
                scaleY = swell
            },
        contentAlignment = Alignment.Center,
    ) {
        GaugeTrack(
            fraction = motion.gauge.fraction(progress.level.fraction, gain?.from),
            style = RingStyle,
            track = MaterialTheme.colorScheme.outline,
            ink = ink,
        )
        GrowthArt(
            kind = kind,
            stage = stage,
            vitality = progress.vitality,
            modifier = Modifier
                .size(ArtSize)
                .growthBounce(kind)
                .testTag(ProgressTestTags.GROWTH)
                .semantics { contentDescription = description },
        )
    }
}

/** Le niveau montré, ses points, la prochaine étape, et une phrase s'il fane. */
@Composable
private fun LevelLines(level: Level, stage: Int, progress: Progress, kind: GrowthKind) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(R.string.progress_level, level.number),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.testTag(ProgressTestTags.LEVEL),
        )
        val points = pluralStringResource(
            R.plurals.progress_level_points,
            level.pointsInto,
            level.pointsInto,
            level.pointsToNext,
        )
        Text(
            text = stringResource(R.string.progress_level_xp, level.pointsInto, level.pointsToNext),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clearAndSetSemantics { contentDescription = points },
        )
        Text(
            text = nextLine(kind, stage),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        vitalityLine(progress.vitality)?.let { line ->
            Text(
                text = stringResource(line),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** La prochaine étape et son niveau, ou le mot qui dit qu'il n'y en a plus. */
@Composable
private fun nextLine(kind: GrowthKind, stage: Int): String {
    val level = Growth.nextStageLevel(stage) ?: return stringResource(R.string.progress_growth_last)
    return stringResource(R.string.progress_growth_next, level, stringResource(growthStageName(kind, stage + 1)))
}

/** Une phrase seulement s'il fane ou se remet : sinon, rien à dire. */
private fun vitalityLine(vitality: Vitality): Int? = when (vitality) {
    Vitality.FLOURISHING -> null
    Vitality.WILTED -> R.string.progress_growth_wilted
    Vitality.RECOVERING -> R.string.progress_growth_recovering
}

private val RingSize: Dp = 112.dp

/** Le dessin tient dans l'anneau, sans toucher la jauge. */
private val ArtSize: Dp = 80.dp

/** Le trait de l'anneau d'accueil, à l'échelle de l'en-tête. */
private val RingStyle = GaugeStyle(thickness = 6.dp, sparkReach = 28.dp, sparkRadius = 3.dp, tipRadius = 9.dp)
