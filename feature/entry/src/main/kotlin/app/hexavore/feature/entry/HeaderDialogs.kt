package app.hexavore.feature.entry

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/** La confirmation d'une suppression : un plat entier disparaît. */
@Composable
internal fun DeleteDishDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringOf(R.string.entry_delete_title)) },
        text = { Text(text = stringOf(R.string.entry_delete_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(text = stringOf(R.string.entry_delete_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = stringOf(R.string.entry_delete_cancel)) }
        },
    )
}

/** Ce que le bouton de signalement fait, dit avant : un courriel s'ouvre, photo jointe. */
@Composable
internal fun ReportDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringOf(R.string.entry_report_explain_title)) },
        text = { Text(text = stringOf(R.string.entry_report_explain_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(text = stringOf(R.string.entry_report_explain_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = stringOf(R.string.entry_report_explain_cancel)) }
        },
    )
}

@Composable
private fun stringOf(id: Int): String = androidx.compose.ui.res.stringResource(id)
