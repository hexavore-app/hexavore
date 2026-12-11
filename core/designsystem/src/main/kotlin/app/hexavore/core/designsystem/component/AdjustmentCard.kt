package app.hexavore.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.DesignSystemTestTags
import app.hexavore.core.designsystem.R
import app.hexavore.core.designsystem.preview.NeonPreviews
import app.hexavore.core.designsystem.preview.PreviewSurface
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.goal.AdjustmentSuggestion
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.profile.kilogramsToPounds
import kotlin.math.abs

/**
 * La carte d'ajustement et ses trois issues : *Accepter* écrit, *Ignorer* revient dans deux
 * semaines, *Ne plus proposer* éteint l'adaptation. Ici car le journal de poids et
 * l'accueil la portent.
 *
 * Le rythme est écrit signé (« −0,2 kg/semaine »), dans le système choisi : raconté, il se
 * lirait à l'envers quand les deux rythmes n'ont pas le même sens.
 */
@Composable
fun AdjustmentCard(
    suggestion: AdjustmentSuggestion,
    units: UnitSystem,
    onAccept: () -> Unit,
    onIgnore: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.ds_adjustment_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(
                    R.string.ds_adjustment_body,
                    pace(suggestion.actualWeeklyKg, units),
                    pace(suggestion.aimedWeeklyKg, units),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = question(suggestion.deltaKcal),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Answers(onAccept = onAccept, onIgnore = onIgnore, onStop = onStop)
        }
    }
}

/** Seul *Accepter*, qui écrit, porte le bouton plein. */
@Composable
private fun Answers(onAccept: () -> Unit, onIgnore: () -> Unit, onStop: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NeonButton(
                text = stringResource(R.string.ds_adjustment_accept),
                onClick = onAccept,
                macro = Macro.CALORIES,
                style = NeonButtonStyle.FILLED,
                modifier = Modifier.testTag(DesignSystemTestTags.ADJUST_ACCEPT),
            )
            TextButton(onClick = onIgnore, modifier = Modifier.testTag(DesignSystemTestTags.ADJUST_IGNORE)) {
                Text(stringResource(R.string.ds_adjustment_ignore))
            }
        }
        // Seule reponse durable : a part, pour ne pas la toucher en visant « Ignorer ».
        TextButton(onClick = onStop, modifier = Modifier.testTag(DesignSystemTestTags.ADJUST_STOP)) {
            Text(
                text = stringResource(R.string.ds_adjustment_stop),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * « −0,2 kg/semaine », « +0,3 kg/semaine » ou « stable ». Le seuil de stabilité reste en
 * kilos, pour juger pareil dans les deux systèmes.
 */
@Composable
private fun pace(weeklyKg: Double, units: UnitSystem): String = when {
    abs(weeklyKg) < STEADY_KG_PER_WEEK -> stringResource(R.string.ds_adjustment_pace_steady)
    units == UnitSystem.IMPERIAL -> stringResource(
        if (weeklyKg < 0) R.string.ds_adjustment_pace_loss_pounds else R.string.ds_adjustment_pace_gain_pounds,
        kilogramsToPounds(abs(weeklyKg)),
    )
    weeklyKg < 0 -> stringResource(R.string.ds_adjustment_pace_loss, abs(weeklyKg))
    else -> stringResource(R.string.ds_adjustment_pace_gain, weeklyKg)
}

/** Le sens de la correction est dit par un verbe, jamais par le signe d'un nombre. */
@Composable
private fun question(deltaKcal: Int): String = if (deltaKcal < 0) {
    stringResource(R.string.ds_adjustment_reduce, abs(deltaKcal))
} else {
    stringResource(R.string.ds_adjustment_raise, deltaKcal)
}

/** En deçà, pas de rythme : l'arrondi annoncerait du bruit. */
private const val STEADY_KG_PER_WEEK = 0.05

// --- Aperçu -------------------------------------------------------------------

@NeonPreviews
@Composable
private fun AdjustmentCardPreview() {
    PreviewSurface {
        AdjustmentCard(
            suggestion = AdjustmentSuggestion(
                actualWeeklyKg = -0.2,
                aimedWeeklyKg = -0.5,
                current = DailyGoal(2400.0, 150.0, 255.0, 60.0, 67.0, 30.0),
                proposed = DailyGoal(2250.0, 150.0, 218.0, 56.0, 62.0, 30.0),
            ),
            units = UnitSystem.METRIC,
            onAccept = {},
            onIgnore = {},
            onStop = {},
        )
    }
}
