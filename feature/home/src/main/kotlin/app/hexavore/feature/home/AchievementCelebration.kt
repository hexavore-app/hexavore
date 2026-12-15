package app.hexavore.feature.home

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.component.Celebration
import app.hexavore.core.designsystem.component.GrowthArt
import app.hexavore.core.designsystem.component.growthKindName
import app.hexavore.core.designsystem.component.growthStageName
import app.hexavore.domain.progress.Achievement

/** Un palier se fête par son nom ; un niveau par son numéro, et l'étape nouvelle de ce qui pousse. */
@Composable
internal fun AchievementCelebration(achievement: Achievement, progress: ProgressPanel, origin: Offset? = null) {
    val modifier = Modifier.safeDrawingPadding()
    when (achievement) {
        is Achievement.BadgeUnlocked -> Celebration(
            title = stringResource(R.string.home_celebration_title),
            subtitle = badgeLabel(achievement.badge),
            onDone = progress.onCelebrated,
            modifier = modifier,
            origin = origin,
        )
        is Achievement.LevelReached -> {
            val stage = achievement.newStage
            Celebration(
                title = stringResource(R.string.home_celebration_level, achievement.level),
                subtitle = if (stage == null) {
                    stringResource(R.string.home_celebration_level_body)
                } else {
                    stringResource(
                        R.string.home_celebration_stage,
                        stringResource(growthKindName(progress.growthKind)),
                        stringResource(growthStageName(progress.growthKind, stage)),
                    )
                },
                onDone = progress.onCelebrated,
                modifier = modifier,
                origin = origin,
                art = stage?.let {
                    {
                        GrowthArt(
                            kind = progress.growthKind,
                            stage = it,
                            vitality = progress.progress.vitality,
                            modifier = Modifier.size(CelebrationArtSize),
                        )
                    }
                },
            )
        }
    }
}

/** Ce qui pousse, en grand au-dessus du niveau : on doit voir ce qui a changé. */
private val CelebrationArtSize = 132.dp
