package app.hexavore.core.designsystem.component

import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.R
import app.hexavore.domain.progress.Achievement
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Vitality

/**
 * Un niveau se fête par son numéro, et l'étape nouvelle de ce qui pousse : sur l'accueil
 * quand un plat le fait passer, dans la progression quand une récompense récupérée le fait.
 */
@Composable
fun LevelCelebration(
    reached: Achievement.LevelReached,
    kind: GrowthKind,
    vitality: Vitality,
    onDone: () -> Unit,
    origin: Offset? = null,
) {
    val stage = reached.newStage
    Celebration(
        title = stringResource(R.string.ds_celebration_level, reached.level),
        subtitle = if (stage == null) {
            stringResource(R.string.ds_celebration_level_body)
        } else {
            stringResource(
                R.string.ds_celebration_stage,
                stringResource(growthKindName(kind)),
                stringResource(growthStageName(kind, stage)),
            )
        },
        onDone = onDone,
        modifier = Modifier.safeDrawingPadding(),
        origin = origin,
        art = stage?.let {
            { GrowthArt(kind = kind, stage = it, vitality = vitality, modifier = Modifier.size(CelebrationArtSize)) }
        },
    )
}

/** Ce qui pousse, en grand au-dessus du niveau : on doit voir ce qui a changé. */
private val CelebrationArtSize = 132.dp
