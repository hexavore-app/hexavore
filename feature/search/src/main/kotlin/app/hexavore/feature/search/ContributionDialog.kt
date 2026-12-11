package app.hexavore.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.food.ContributionOutcome
import app.hexavore.domain.food.FoodContribution
import app.hexavore.domain.nutrition.Macro
import kotlin.math.roundToInt

/**
 * La proposition d'envoyer la fiche à Open Food Facts, juste après sa création pour un
 * produit que le scan n'a pas trouvé. Le récapitulatif montre chaque fois les champs
 * exacts : c'est public et définitif.
 */
@Composable
internal fun ContributionDialog(state: CustomFoodUiState.Offering, actions: CustomFoodActions) {
    when (val outcome = state.outcome) {
        null -> ContributionOffer(state, actions)
        else -> ContributionResult(outcome, actions)
    }
}

@Composable
private fun ContributionOffer(state: CustomFoodUiState.Offering, actions: CustomFoodActions) {
    AlertDialog(
        onDismissRequest = actions.onDeclineContribution,
        title = { Text(stringResource(R.string.contribute_title)) },
        text = { ContributionSummary(state.contribution) },
        confirmButton = {
            TextButton(
                onClick = actions.onContribute,
                enabled = !state.sending,
                modifier = Modifier.testTag(SearchTestTags.CONTRIBUTE),
            ) {
                Text(stringResource(if (state.sending) R.string.contribute_sending else R.string.contribute_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = actions.onDeclineContribution,
                enabled = !state.sending,
                modifier = Modifier.testTag(SearchTestTags.DECLINE),
            ) {
                Text(stringResource(R.string.contribute_decline))
            }
        },
    )
}

/**
 * Ce qui part, champ par champ. Les teneurs inconnues ne partent pas : un blanc effacerait
 * la valeur de quelqu'un d'autre.
 */
@Composable
private fun ContributionSummary(contribution: FoodContribution) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(R.string.contribute_body),
            style = MaterialTheme.typography.bodyMedium,
        )
        Line(stringResource(R.string.contribute_field_barcode), contribution.barcode.value)
        Line(stringResource(R.string.contribute_field_name), contribution.name)
        contribution.brand?.let { Line(stringResource(R.string.contribute_field_brand), it) }
        Macro.entries.forEach { macro ->
            contribution.per100g[macro]?.let { value ->
                // Le libelle porte deja son unite : « Calories (kcal) : 39 kcal » la dirait deux fois.
                Line(stringResource(macro.contributionLabel), value.roundToInt().toString())
            }
        }
        Text(
            text = stringResource(R.string.contribute_warning),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Line(label: String, value: String) {
    Text(
        text = "$label : $value",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * La réponse du service : quatre phrases, « Réessayer » seulement pour deux. Un refus du
 * service garde sa propre phrase.
 */
@Composable
private fun ContributionResult(outcome: ContributionOutcome, actions: CustomFoodActions) {
    val message = when (outcome) {
        ContributionOutcome.Sent -> stringResource(R.string.contribute_sent)
        ContributionOutcome.Rejected -> stringResource(R.string.contribute_rejected)
        ContributionOutcome.Unreachable -> stringResource(R.string.contribute_unreachable)
        is ContributionOutcome.Refused -> stringResource(R.string.contribute_refused, outcome.reason)
    }
    val retryable = outcome is ContributionOutcome.Unreachable

    AlertDialog(
        onDismissRequest = actions.onDeclineContribution,
        title = { Text(stringResource(R.string.contribute_title)) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = if (retryable) actions.onContribute else actions.onDeclineContribution) {
                Text(stringResource(if (retryable) R.string.contribute_retry else R.string.contribute_close))
            }
        },
        dismissButton = {
            if (retryable) {
                TextButton(onClick = actions.onDeclineContribution) {
                    Text(stringResource(R.string.contribute_close))
                }
            }
        },
    )
}

private val Macro.contributionLabel: Int
    get() = when (this) {
        Macro.CALORIES -> R.string.custom_field_calories
        Macro.PROTEIN -> R.string.custom_field_protein
        Macro.CARBS -> R.string.custom_field_carbs
        Macro.SUGARS -> R.string.custom_field_sugars
        Macro.FAT -> R.string.custom_field_fat
        Macro.FIBER -> R.string.custom_field_fiber
    }
