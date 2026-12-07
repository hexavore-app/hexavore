package app.hexavore.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.component.NeonButton
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.diary.DaySummary
import app.hexavore.domain.nutrition.Macro
import kotlin.math.roundToInt

/** Sans objectif : une invitation à le calculer, pas six jauges vides. */
@Composable
internal fun NoGoal(onSetUpGoal: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(
            text = stringResource(R.string.home_no_goal_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.home_no_goal_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NeonButton(text = stringResource(R.string.home_no_goal_action), onClick = onSetUpGoal)
    }
}

/**
 * Une journée d'avant le premier objectif : une explication, sans bouton (il relançait
 * l'onboarding).
 */
@Composable
internal fun BeforeFirstGoal() {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            text = stringResource(R.string.home_before_goal_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.home_before_goal_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Les six totaux sans référence : la mesure reste, la comparaison manque. */
@Composable
internal fun MacroTotalsOnly(summary: DaySummary) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Macro.entries.forEach { macro ->
            val total = summary.totals[macro]
            Text(
                text = stringResource(
                    R.string.home_total_line,
                    stringResource(macro.labelRes),
                    total.value.roundToInt(),
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * « Je n'ai pas pu lire », plutôt qu'une journée vide. Un encart, pas un dialogue : il
 * suffit de relire.
 */
@Composable
internal fun UnreadableDay(onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(
            text = stringResource(R.string.home_error_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.error,
        )
        Text(
            text = stringResource(R.string.home_error_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NeonButton(text = stringResource(R.string.home_error_retry), onClick = onRetry)
    }
}

/**
 * Une journée sans saisie. Un jour passé vide se dit au passé, et invite à noter l'oubli.
 *
 * @param past `true` pour une journée antérieure à aujourd'hui.
 */
@Composable
internal fun EmptyDay(past: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            text = stringResource(if (past) R.string.home_empty_past_title else R.string.home_empty_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(if (past) R.string.home_empty_past_body else R.string.home_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
