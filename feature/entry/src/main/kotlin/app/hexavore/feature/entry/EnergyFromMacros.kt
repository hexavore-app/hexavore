package app.hexavore.feature.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.nutrition.EnergyProposal
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.energyProposal
import kotlin.math.roundToInt

/**
 * L'énergie que l'écran propose à partir des macros (règlement UE 1169/2011), en pastille à
 * toucher : elle ne s'écrit jamais seule dans un champ. La règle est dans le domaine
 * ([app.hexavore.domain.nutrition.energyProposal]).
 */
@Composable
internal fun EnergyProposalRow(line: EntryFormLine, actions: EntryActions) {
    val proposal = line.energyProposal ?: return
    val kcal = proposal.kcal.roundToInt()

    // La description dit que l'appui remplace la valeur du champ.
    val spoken = stringResource(R.string.entry_energy_proposal_a11y, kcal)

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        AssistChip(
            onClick = { actions.onLineEdit(line.id, LineEdit.AcceptEnergy) },
            label = { Text(stringResource(R.string.entry_energy_proposal, kcal)) },
            modifier = Modifier.semantics { contentDescription = spoken },
        )
        if (proposal.withoutFiber) {
            // La valeur est minoree (fibres ignorees), et le dit.
            Text(
                text = stringResource(R.string.entry_energy_without_fiber),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Ce que les macros de cette ligne donneraient, s'il y a lieu de le proposer. */
internal val EntryFormLine.energyProposal: EnergyProposal?
    get() = toDraftLine().values.energyProposal

/**
 * La même ligne, l'énergie remplacée par le calcul : arrondie à l'entier, marquée `edited`
 * (elle cesse de suivre la quantité), et [EntryFormLine.revision] avance, sans quoi le
 * champ, qui tient son texte, afficherait l'ancienne valeur.
 */
internal fun EntryFormLine.withComputedEnergy(): EntryFormLine {
    val proposal = energyProposal ?: return this
    return copy(
        macros = macros + (Macro.CALORIES to proposal.kcal.roundToInt().toString()),
        edited = edited + Macro.CALORIES,
        // Elle ne vient plus d'une fiche completee : le pointille tombe.
        estimated = estimated - Macro.CALORIES,
        revision = revision + 1,
    )
}
