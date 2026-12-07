package app.hexavore.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import app.hexavore.core.designsystem.component.MacroShareBar
import app.hexavore.core.designsystem.component.initialRes
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.diary.DishSummary
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.MacroTotal

/**
 * Ce que le plat a apporté au-delà des calories, chaque chiffre à la couleur et à
 * l'initiale de sa macro.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DishMacros(summary: DishSummary, goal: DailyGoal?) {
    // `map` est inline (stringResource y est appelable), `joinToString` non.
    val parts = CHIP_MACROS.map { macro ->
        val value = stringResource(R.string.home_macro_grams, formatGrams(summary.totals[macro].value))
        "${stringResource(macro.labelRes)} $value"
    }
    val spoken = parts.joinToString(separator = ", ")

    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        CHIP_MACROS.forEach { macro ->
            Shared(macro = macro, share = summary.share(macro, goal)) {
                MacroChip(macro, summary.totals[macro])
            }
        }
    }
}

@Composable
private fun MacroChip(macro: Macro, total: MacroTotal) {
    Text(
        text = stringResource(
            R.string.home_macro_chip,
            stringResource(macro.initialRes),
            stringResource(R.string.home_macro_grams, formatGrams(total.value)),
        ),
        style = MaterialTheme.typography.labelSmall,
        color = NeonTheme.macros[macro].base,
    )
}

/**
 * Un chiffre et, sous lui, une barre de sa largeur pour la part de la journée. `null` sans
 * objectif : pas de barre, le chiffre reste.
 */
@Composable
internal fun Shared(macro: Macro, share: Float?, value: @Composable () -> Unit) {
    Column(
        // `IntrinsicSize.Max` : sinon la barre `fillMaxWidth` etirerait la colonne.
        modifier = Modifier.width(IntrinsicSize.Max),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        value()
        share?.let { MacroShareBar(macro = macro, share = it) }
    }
}

/**
 * La part d'une macro sur l'objectif du jour, plafonnée à 1. `null` sans objectif ou sur un
 * objectif nul.
 */
internal fun DishSummary.share(macro: Macro, goal: DailyGoal?): Float? = shareOf(totals[macro].value, macro, goal)

/** Les cinq macros affichées par plat. Les calories ont déjà leur chiffre en tête. */
private val CHIP_MACROS = listOf(Macro.PROTEIN, Macro.CARBS, Macro.SUGARS, Macro.FAT, Macro.FIBER)
