package app.hexavore.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.component.WholeNumberField
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.nutrition.Macro
import kotlin.math.roundToInt

/**
 * Les six compteurs et le switch : calculés (en lecture) ou saisis (six champs qu'aucun
 * recalcul ne touche). Rien tant que le formulaire est incomplet.
 */
@Composable
internal fun CountersSection(state: ProfileUiState, actions: ProfileActions) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionTitle(stringResource(R.string.profile_counters_title))
        ModeSwitch(manual = state.form.manual, onManual = actions.onManual)
        Body(
            stringResource(if (state.form.manual) R.string.profile_mode_manual else R.string.profile_mode_calculated),
        )

        val calculated = state.plan?.goal
        when {
            // Un champ vide se dit au refus, par la barre.
            state.form.manual -> Macro.entries.forEach { MacroField(it, state.form.macros[it], actions) }
            calculated == null -> Body(stringResource(R.string.profile_counters_unavailable))
            else -> Macro.entries.forEach { CounterLine(it, calculated[it]) }
        }
    }
}

@Composable
private fun CounterLine(macro: Macro, value: Double) {
    ReadLine(
        stringResource(
            R.string.profile_counter_line,
            stringResource(macro.labelRes),
            value.roundToInt(),
            stringResource(macro.unitRes),
        ),
    )
}

/** Un compteur saisi. `initial` n'est lu qu'à la bascule : rien ne le réécrit ensuite. */
@Composable
private fun MacroField(macro: Macro, value: Double?, actions: ProfileActions) {
    // Des entiers, et le champ dit pourquoi il refuse une virgule.
    WholeNumberField(
        initial = value?.roundToInt()?.toString().orEmpty(),
        onValueChange = { actions.onMacroChange(macro, it.toDoubleOrNull()) },
        label = stringResource(
            R.string.profile_counter_field,
            stringResource(macro.labelRes),
            stringResource(macro.unitRes),
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}
