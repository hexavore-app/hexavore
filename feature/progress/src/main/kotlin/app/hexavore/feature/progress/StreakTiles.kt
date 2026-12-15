package app.hexavore.feature.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.component.drawSnowflake
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.Joker
import app.hexavore.domain.progress.Streaks
import app.hexavore.domain.progress.Tally
import app.hexavore.domain.progress.WeekDay

/**
 * Les deux séries côte à côte : celle de saisie avec sa semaine en pastilles, la dorée avec
 * son record. Aucun chiffre n'est un jugement : une série cassée se lit « 0 ».
 */
@Composable
internal fun StreakTiles(streaks: Streaks, tally: Tally) {
    // Les deux tuiles a la meme hauteur, quel que soit leur pied.
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        val logged = streaks.week.count { it.logged }
        val saved = streaks.week.count { it.frozen }
        val week = pluralStringResource(R.plurals.progress_week_logged_a11y, logged, logged) +
            if (saved > 0) ", " + pluralStringResource(R.plurals.progress_week_saved_a11y, saved, saved) else ""
        StreakTile(
            family = Badge.Family.STREAK,
            days = streaks.logging,
            label = pluralStringResource(R.plurals.progress_streak_days, streaks.logging),
            detail = week,
            modifier = Modifier.weight(1f).fillMaxHeight().testTag(ProgressTestTags.STREAK),
        ) { WeekDots(streaks.week) }
        val record = stringResource(R.string.progress_record, tally.bestPerfectStreak)
        StreakTile(
            family = Badge.Family.PERFECT,
            days = streaks.perfect,
            label = pluralStringResource(R.plurals.progress_perfect_days, streaks.perfect),
            detail = record,
            modifier = Modifier.weight(1f).fillMaxHeight().testTag(ProgressTestTags.PERFECT),
        ) {
            Text(
                text = record,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Une série : son signe, le chiffre en grand dans sa teinte, ce qu'il compte, puis [footer]. */
@Composable
private fun StreakTile(
    family: Badge.Family,
    days: Int,
    label: String,
    detail: String,
    modifier: Modifier = Modifier,
    footer: @Composable () -> Unit,
) {
    val ink = family.ink()
    Card(modifier = modifier.clearAndSetSemantics { contentDescription = "$days $label. $detail" }) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            FamilyGlyph(family, ink)
            Text(text = days.toString(), style = MaterialTheme.typography.displaySmall, color = ink)
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            footer()
        }
    }
}

/**
 * Les sept derniers jours : plein s'il est noté, un flocon si un joker l'a sauvé, un cerne
 * en tirets pour aujourd'hui pas encore noté, un cerne simple sinon. La forme distingue,
 * pas la teinte seule.
 */
@Composable
private fun WeekDots(week: List<WeekDay>) {
    val ink = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.outline
    Row(horizontalArrangement = Arrangement.spacedBy(DotGap)) {
        week.forEachIndexed { index, day ->
            val today = index == week.lastIndex
            Canvas(modifier = Modifier.size(DotSize)) {
                val radius = size.minDimension / 2f
                val stroke = DotStroke.toPx()
                when {
                    day.logged -> drawCircle(ink, radius)
                    day.frozen -> {
                        drawCircle(ink, radius - stroke / 2f, alpha = FROST_ALPHA)
                        drawSnowflake(ink, center, arm = radius * SNOW_ARM, stroke = stroke)
                    }
                    today -> drawCircle(
                        ink,
                        radius - stroke / 2f,
                        style = Stroke(
                            stroke,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(
                                    stroke * 2,
                                    stroke * 2,
                                ),
                            ),
                        ),
                    )
                    else -> drawCircle(empty, radius - stroke / 2f, style = Stroke(stroke))
                }
            }
        }
    }
}

/**
 * Les jokers en jetons, ceux en réserve allumés, et quand vient le suivant ; ou que la
 * réserve est pleine.
 */
@Composable
internal fun JokerTile(streaks: Streaks) {
    val held = streaks.jokers
    val title = pluralStringResource(R.plurals.progress_jokers, held, held)
    val next = streaks.daysToNextJoker?.let { pluralStringResource(R.plurals.progress_jokers_next, it, it) }
        ?: stringResource(R.string.progress_jokers_full)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(ProgressTestTags.JOKERS)
            .semantics(mergeDescendants = true) { },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(Joker.MAX_HELD) { index -> JokerToken(lit = index < held) }
            Column {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = next,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun JokerToken(lit: Boolean) {
    val ink: Color = if (lit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Canvas(modifier = Modifier.size(TokenSize)) {
        drawSnowflake(ink, center, arm = size.minDimension / 2f * TOKEN_ARM, stroke = TokenStroke.toPx())
    }
}

private val DotSize: Dp = 12.dp
private val DotGap: Dp = 4.dp
private val DotStroke: Dp = 1.dp
private const val FROST_ALPHA = 0.3f
private const val SNOW_ARM = 0.8f

private val TokenSize: Dp = 26.dp
private val TokenStroke: Dp = 1.8.dp
private const val TOKEN_ARM = 0.85f
