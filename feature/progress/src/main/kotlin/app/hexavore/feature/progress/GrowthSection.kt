package app.hexavore.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.component.GrowthArt
import app.hexavore.core.designsystem.component.growthDescription
import app.hexavore.core.designsystem.component.growthStageName
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.progress.Growth
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Progress
import app.hexavore.domain.progress.Vitality

/**
 * Ce qui pousse, en tête de la progression : le dessin, l'étape, la suivante, puis les huit
 * étapes en bande, celles à venir estompées. Rien à régler ici : le choix est dans
 * l'apparence, comme le thème.
 */
@Composable
internal fun GrowthSection(progress: Progress, kind: GrowthKind) {
    val stage = progress.stage
    val stages = Growth.STAGE_LEVELS.size
    val description = growthDescription(kind, stage, progress.vitality)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.cardPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            GrowthArt(
                kind = kind,
                stage = stage,
                vitality = progress.vitality,
                modifier = Modifier
                    .size(HeroSize)
                    .growthBounce(kind)
                    .testTag(ProgressTestTags.GROWTH)
                    .semantics { contentDescription = description },
            )
            Text(
                text = stringResource(R.string.progress_growth_stage, stage + 1, stages),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(growthStageName(kind, stage)),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = nextLine(kind, stage),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            vitalityLine(progress.vitality)?.let { line ->
                Text(
                    text = stringResource(line),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
            }
            StageStrip(kind = kind, reached = stage)
            Text(
                text = stringResource(R.string.progress_growth_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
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

/**
 * Les huit étapes en vignettes, avec leur niveau. Les vignettes ne disent rien au lecteur
 * d'écran : l'étape et la suivante viennent d'être lues.
 */
@Composable
private fun StageStrip(kind: GrowthKind, reached: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Growth.STAGE_LEVELS.forEachIndexed { stage, level ->
            Column(
                modifier = Modifier.weight(1f).alpha(if (stage <= reached) 1f else UPCOMING_ALPHA),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                GrowthArt(
                    kind = kind,
                    stage = stage,
                    vitality = Vitality.FLOURISHING,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                )
                Text(
                    text = level.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private val HeroSize: Dp = 152.dp

/** Les étapes à venir : on les devine, sans qu'elles volent la vedette. */
private const val UPCOMING_ALPHA = 0.3f
