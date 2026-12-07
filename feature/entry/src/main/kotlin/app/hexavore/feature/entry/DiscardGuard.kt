package app.hexavore.feature.entry

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource

/**
 * Le retour du système, sur un brouillon qui perdrait quelque chose (jusqu'à une
 * proposition d'IA payée).
 *
 * Le retour seulement : il part sans le vouloir (un glissement depuis le bord), alors
 * qu'« Annuler » se vise. Une question par tentative. Pendant l'écriture, le retour ne fait
 * rien, comme « Annuler », grisé.
 */
@Composable
internal fun DiscardGuard(state: EntryUiState.Content, onDiscard: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = state.saving || state.unsaved) {
        if (!state.saving) asking = true
    }

    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(text = stringResource(R.string.entry_discard_title)) },
            text = { Text(text = stringResource(R.string.entry_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        asking = false
                        onDiscard()
                    },
                ) { Text(text = stringResource(R.string.entry_discard_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { asking = false }) {
                    Text(text = stringResource(R.string.entry_discard_cancel))
                }
            },
        )
    }
}
