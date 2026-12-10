package app.hexavore.feature.search

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource

/**
 * La suppression d'une fiche personnelle, confirmée. Citée par des entrées, la phrase dit
 * qu'elles gardent leurs valeurs.
 */
@Composable
internal fun DeleteConfirmation(deletion: FoodDeletion, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.search_delete_title, deletion.food.name)) },
        text = {
            Text(
                text = if (deletion.usedEntries > 0) {
                    pluralStringResource(R.plurals.search_delete_used, deletion.usedEntries, deletion.usedEntries)
                } else {
                    stringResource(R.string.search_delete_unused)
                },
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.search_delete_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.search_delete_cancel)) } },
    )
}
