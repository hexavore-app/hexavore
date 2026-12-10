package app.hexavore.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.diary.MacroSources
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.MacroTotal
import kotlin.math.roundToInt

/**
 * Ce qui a donné une macro, dans une bulle contre son quartier : cinq aliments, puis le
 * reste compté en une ligne (sinon la somme lue passerait pour le total).
 */
@Composable
internal fun MacroSourcesBubble(sources: MacroSources, total: MacroTotal, goal: DailyGoal?) {
    Column(
        modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        BubbleHeader(sources.macro, total, goal)
        sources.top.forEach { SourceRow(sources.macro, it.name, it.value, goal) }
        sources.others?.let {
            SourceRow(
                macro = sources.macro,
                name = pluralStringResource(R.plurals.home_sources_others, it.count, it.count),
                value = it.value,
                goal = goal,
                faded = true,
            )
        }
        if (sources.unknown.isNotEmpty()) UnknownNote(sources.unknown)
    }
}

/** Le nom de la macro, et où elle en est du jour. La même phrase que sa barre, en plus court. */
@Composable
private fun BubbleHeader(macro: Macro, total: MacroTotal, goal: DailyGoal?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(macro.labelRes),
            style = MaterialTheme.typography.titleSmall,
            color = NeonTheme.macros[macro].base,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = goal?.get(macro)?.let {
                stringResource(R.string.home_sources_of_goal, macro.amount(total.value), macro.amount(it))
            } ?: macro.amount(total.value),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Un aliment, ce qu'il a donné, et sa part, avec la barre des plats. */
@Composable
private fun SourceRow(macro: Macro, name: String, value: Double, goal: DailyGoal?, faded: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = if (faded) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Shared(macro = macro, share = shareOf(value, macro, goal)) {
            Text(
                text = macro.amount(value),
                style = MaterialTheme.typography.bodyMedium,
                color = NeonTheme.macros[macro].base,
            )
        }
    }
}

/**
 * Les aliments dont la valeur est inconnue, nommés, sans chiffre : le total est minoré, et
 * l'on sait quoi corriger.
 */
@Composable
private fun UnknownNote(names: List<String>) {
    Text(
        text = stringResource(R.string.home_sources_unknown, names.joinToString(separator = ", ")),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Les calories entières, les grammes à une décimale au plus. */
@Composable
private fun Macro.amount(value: Double): String = when (this) {
    Macro.CALORIES -> stringResource(R.string.home_dish_kcal, value.roundToInt())
    else -> stringResource(R.string.home_macro_grams, formatGrams(value))
}

/**
 * La part d'une valeur sur l'objectif du jour, plafonnée à 1. `null` sans objectif ou sur
 * un objectif nul.
 */
internal fun shareOf(value: Double, macro: Macro, goal: DailyGoal?): Float? {
    val target = goal?.get(macro)?.takeIf { it > 0.0 } ?: return null
    return (value / target).toFloat().coerceIn(0f, 1f)
}
