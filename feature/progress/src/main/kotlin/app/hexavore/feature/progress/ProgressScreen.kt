package app.hexavore.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.ScreenTopBar
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Joker
import app.hexavore.domain.progress.Progress

/** L'écran de progression, branché sur le graphe d'injection. */
@Composable
internal fun ProgressRoute(onClose: () -> Unit, viewModel: ProgressViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val kind by viewModel.growthKind.collectAsStateWithLifecycle()

    ProgressScreen(progress = state, kind = kind, onClose = onClose)
}

/**
 * La progression dépliée : ce qui pousse, les séries, le niveau, puis les paliers. Aucun chiffre n'est un
 * jugement : une série cassée se lit « 0 jour ».
 */
@Composable
internal fun ProgressScreen(progress: Progress, kind: GrowthKind, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.progress_title),
                onClose = onClose,
                closeLabel = stringResource(R.string.progress_close),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Spacing.screenMargin)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            GrowthSection(progress = progress, kind = kind)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                StreakCard(
                    days = progress.streaks.logging,
                    label = stringResource(R.string.progress_streak_logging),
                    hint = stringResource(R.string.progress_streak_logging_hint),
                    modifier = Modifier.weight(1f),
                )
                StreakCard(
                    days = progress.streaks.perfect,
                    label = stringResource(R.string.progress_streak_perfect),
                    hint = stringResource(R.string.progress_streak_perfect_hint),
                    modifier = Modifier.weight(1f),
                )
            }

            JokerLine(progress.streaks.jokers)
            LevelBlock(progress)
            BadgeSection(progress)
        }
    }
}

/** Une série : le chiffre en grand, le mot qui dit laquelle. */
@Composable
private fun StreakCard(days: Int, label: String, hint: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text(text = days.toString(), style = MaterialTheme.typography.displayMedium)
        Text(
            text = pluralStringResource(R.plurals.progress_days, days, days),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = label, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Les jokers en réserve, et comment on les gagne : sans ça, l'annonce tomberait du ciel. */
@Composable
private fun JokerLine(jokers: Int) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text(
            text = pluralStringResource(R.plurals.progress_jokers, jokers, jokers),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = stringResource(R.string.progress_jokers_hint, Joker.EARNED_EVERY, Joker.MAX_HELD),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Le niveau : une jauge, et les nombres dessous. */
@Composable
private fun LevelBlock(progress: Progress) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            text = stringResource(R.string.progress_level, progress.level.number),
            style = MaterialTheme.typography.headlineSmall,
        )
        LinearProgressIndicator(
            progress = { progress.level.fraction },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = pluralStringResource(
                R.plurals.progress_level_points,
                progress.level.pointsInto,
                progress.level.pointsInto,
                progress.level.pointsToNext,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
