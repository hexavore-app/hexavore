package app.hexavore.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import app.hexavore.core.designsystem.component.TrendGlyph
import app.hexavore.core.designsystem.component.WithNoticeDot
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.notice.Notice
import app.hexavore.feature.home.tour.TourAnchors
import app.hexavore.feature.home.tour.TourTarget
import app.hexavore.feature.home.tour.tourAnchorOrNot
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Le titre du jour, et les deux portes : le poids et le profil. Hors d'aujourd'hui, le
 * titre est la date, et [TodayChip] apparaît dessous.
 */
@Composable
internal fun DayHeader(
    actions: HomeActions,
    day: LocalDate?,
    today: LocalDate,
    swipe: DaySwipeState,
    onBackToToday: () -> Unit,
    notices: Set<Notice> = emptySet(),
    /**
     * La progression, pour l'anneau de niveau. Sans défaut : un appelant qui l'oubliait
     * montrait un niveau 1 inerte.
     */
    progress: ProgressPanel,
    /** L'anneau pendant qu'il avance, mené par l'accueil avec le halo. */
    ring: RingMotion,
    anchors: TourAnchors? = null,
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        DayTitle(actions, day, today, swipe, notices, progress, ring, anchors)
        // Rien quand on est aujourd'hui.
        AnimatedVisibility(visible = day != null) { TodayChip(onBackToToday) }
    }
}

/**
 * Le chemin visible du retour à aujourd'hui (le retour du système y ramène aussi, sans se
 * voir).
 */
@Composable
private fun TodayChip(onBackToToday: () -> Unit) {
    AssistChip(
        onClick = onBackToToday,
        modifier = Modifier.testTag(HomeTestTags.BACK_TO_TODAY),
        label = { Text(stringResource(R.string.home_back_to_today)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                modifier = Modifier.size(AssistChipDefaults.IconSize),
            )
        },
    )
}

/** L'anneau de niveau, et sa pastille quand une récompense attend d'être récupérée. */
@Composable
private fun LevelWithClaims(progress: ProgressPanel, ring: RingMotion) {
    // Un palier tombe sans fete : sa pastille attend qu'on vienne le recuperer.
    val claimable = progress.progress.claimable.size
    WithNoticeDot(
        visible = claimable > 0,
        label = pluralStringResource(R.plurals.home_level_claimable_a11y, claimable, claimable),
    ) {
        LevelRing(
            progress = progress.progress,
            kind = progress.growthKind,
            onOpen = progress.onOpen,
            modifier = Modifier.testTag(HomeTestTags.LEVEL),
            ring = ring,
            gain = progress.gain,
        )
    }
}

/** La date et les deux icônes, sur une ligne. */
@Composable
private fun DayTitle(
    actions: HomeActions,
    day: LocalDate?,
    today: LocalDate,
    swipe: DaySwipeState,
    notices: Set<Notice>,
    progress: ProgressPanel,
    ring: RingMotion,
    anchors: TourAnchors? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = dayLabelOf(day, today).text(),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .travelling(swipe)
                .pulsing(day),
        )
        // Des icones seules : le titre du jour reste ce qu'on lit d'abord.
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Aujourd'hui seulement.
            if (day == null || day == today) LevelWithClaims(progress, ring)
            IconButton(onClick = actions.onOpenWeight, modifier = Modifier.testTag(HomeTestTags.OPEN_WEIGHT)) {
                WithNoticeDot(
                    visible = Notice.WEIGHT_STALE in notices,
                    label = stringResource(R.string.notice_weight_stale),
                ) {
                    TrendGlyph(contentDescription = stringResource(R.string.home_open_weight))
                }
            }
            IconButton(onClick = actions.onOpenSettings, modifier = Modifier.testTag(HomeTestTags.OPEN_SETTINGS)) {
                // Les deux pastilles d'IA au meme endroit : le meme geste.
                WithNoticeDot(
                    visible = notices.any { it == Notice.AI_NOT_CONFIGURED || it == Notice.AI_KEY_REJECTED },
                    label = stringResource(
                        if (Notice.AI_KEY_REJECTED in notices) {
                            R.string.notice_ai_rejected
                        } else {
                            R.string.notice_ai_absent
                        },
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = stringResource(R.string.home_open_profile),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.tourAnchorOrNot(anchors, TourTarget.SETTINGS),
                    )
                }
            }
        }
    }
}

/**
 * Ce que le titre dit du jour : « Aujourd'hui », « Hier », puis la date longue. Une date
 * égale à aujourd'hui se dit comme aujourd'hui.
 */
internal fun dayLabelOf(day: LocalDate?, today: LocalDate): DayLabel = when (day) {
    null, today -> DayLabel.Today
    today.minusDays(1) -> DayLabel.Yesterday
    today.minusDays(2) -> DayLabel.BeforeYesterday
    else -> DayLabel.On(day)
}

/** Les quatre façons de nommer un jour. Trois sont des mots, la dernière une date. */
internal sealed interface DayLabel {
    data object Today : DayLabel

    data object Yesterday : DayLabel

    data object BeforeYesterday : DayLabel

    data class On(val date: LocalDate) : DayLabel
}

/** La date en format long : « 10/08 » se confond trop vite. */
@Composable
private fun DayLabel.text(): String = when (this) {
    DayLabel.Today -> stringResource(R.string.home_title)
    DayLabel.Yesterday -> stringResource(R.string.home_title_yesterday)
    DayLabel.BeforeYesterday -> stringResource(R.string.home_title_before_yesterday)
    is DayLabel.On -> date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
}

/**
 * Le titre suit la journée d'un tiers et s'efface en chemin. Lu au tracé, pas en
 * composition.
 */
private fun Modifier.travelling(swipe: DaySwipeState): Modifier = graphicsLayer {
    translationX = swipe.offset.value * TITLE_DRIFT
    alpha = 1f - swipe.progress
}

/** Ce que le titre parcourt, rapporté à la journée. Assez pour être solidaire, trop peu pour partir. */
private const val TITLE_DRIFT = 0.35f

/**
 * Le titre marque son arrivée d'une pulsation. Rien si l'appareil demande moins de
 * mouvement.
 */
@Composable
private fun Modifier.pulsing(day: LocalDate?): Modifier {
    val millis = NeonTheme.motion.contentEnterMillis
    val pulse = remember { Animatable(1f) }

    LaunchedEffect(day) {
        if (millis <= 0) return@LaunchedEffect
        pulse.snapTo(PULSE_PEAK)
        pulse.animateTo(1f, tween(millis))
    }

    return graphicsLayer {
        scaleX = pulse.value
        scaleY = pulse.value
        // Depuis le bord gauche.
        transformOrigin = TransformOrigin(0f, PIVOT_MIDDLE)
    }
}

/** Ce que le titre prend en arrivant, avant de revenir. Un douzieme : on le voit sans le lire. */
private const val PULSE_PEAK = 1.08f

private const val PIVOT_MIDDLE = 0.5f
