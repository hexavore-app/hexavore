package app.hexavore.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.LevelCelebration
import app.hexavore.core.designsystem.component.ScreenTopBar
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.progress.Achievement
import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Progress

/** L'écran de progression, branché sur le graphe d'injection. */
@Composable
internal fun ProgressRoute(onClose: () -> Unit, viewModel: ProgressViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val kind by viewModel.growthKind.collectAsStateWithLifecycle()
    val gain by viewModel.gain.collectAsStateWithLifecycle()
    val celebrating by viewModel.celebrating.collectAsStateWithLifecycle()

    ProgressScreen(
        progress = state,
        kind = kind,
        onClose = onClose,
        claims = ProgressClaims(
            gain = gain,
            celebrating = celebrating,
            onClaim = viewModel::onClaim,
            onGainShown = viewModel::onGainShown,
            onCelebrated = viewModel::onCelebrated,
        ),
    )
}

/** Les récompenses à récupérer : celle qui se joue, le niveau à fêter, et les gestes. */
internal data class ProgressClaims(
    val gain: ClaimGain? = null,
    val celebrating: Achievement.LevelReached? = null,
    val onClaim: (Badge) -> Unit = {},
    val onGainShown: () -> Unit = {},
    val onCelebrated: () -> Unit = {},
)

/**
 * La progression dépliée : le niveau autour de ce qui pousse, les deux séries et les
 * jokers, puis les récompenses qui attendent, le prochain palier de chaque famille et la
 * vitrine. Aucun chiffre n'est un jugement : une série cassée se lit « 0 ».
 */
@Composable
internal fun ProgressScreen(
    progress: Progress,
    kind: GrowthKind,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    claims: ProgressClaims = ProgressClaims(),
) {
    val scroll = rememberScrollState()
    val motion = rememberClaimMotion(claims.gain, scroll, claims.onGainShown)
    val inks = listOf(NeonTheme.gold, MaterialTheme.colorScheme.primary)

    Box(modifier = modifier.fillMaxSize().claimOrigin(motion).claimSparks(motion, inks)) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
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
                    .onGloballyPositioned { motion.viewportTop = it.positionInRoot().y }
                    .verticalScroll(scroll)
                    .padding(horizontal = Spacing.screenMargin)
                    .padding(bottom = Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                LevelHeader(progress = progress, kind = kind, gain = claims.gain, motion = motion)
                StreakTiles(streaks = progress.streaks, tally = progress.tally)
                JokerTile(progress.streaks)
                ClaimSection(progress = progress, motion = motion, onClaim = claims.onClaim)
                NextSection(progress)
                Showcase(progress)
                Text(
                    text = stringResource(R.string.progress_growth_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Par-dessus tout, une fois la jauge arrivee.
        claims.celebrating?.let { reached ->
            LevelCelebration(
                reached = reached,
                kind = kind,
                vitality = progress.vitality,
                onDone = claims.onCelebrated,
                origin = motion.ringCentre,
            )
        }
    }
}
