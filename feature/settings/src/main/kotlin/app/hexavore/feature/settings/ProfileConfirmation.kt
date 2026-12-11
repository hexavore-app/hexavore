package app.hexavore.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.nutrition.Macro
import kotlin.math.roundToInt

/**
 * Les six compteurs, anciens face aux nouveaux, avant d'écrire : corriger sa taille déplace
 * l'objectif. Un dialogue, faute d'autre place pour six lignes. Il n'apparaît que si les
 * chiffres bougent.
 */
@Composable
internal fun ConfirmationDialog(before: DailyGoal?, after: DailyGoal, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.profile_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Body(stringResource(R.string.profile_confirm_body))
                Macro.entries.forEach { macro -> ChangeLine(macro, before?.get(macro), after[macro]) }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag(SettingsTestTags.DIALOG_CONFIRM)) {
                Text(stringResource(R.string.profile_confirm_accept))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag(SettingsTestTags.DIALOG_CANCEL)) {
                Text(stringResource(R.string.profile_confirm_cancel))
            }
        },
    )
}

/** « Protéines : 144 → 150 g ». Sans ancien chiffre, seulement le nouveau. */
@Composable
private fun ChangeLine(macro: Macro, before: Double?, after: Double) {
    val label = stringResource(macro.labelRes)
    val unit = stringResource(macro.unitRes)
    ReadLine(
        if (before == null) {
            stringResource(R.string.profile_confirm_line_new, label, after.roundToInt(), unit)
        } else {
            stringResource(R.string.profile_confirm_line, label, before.roundToInt(), after.roundToInt(), unit)
        },
    )
}
