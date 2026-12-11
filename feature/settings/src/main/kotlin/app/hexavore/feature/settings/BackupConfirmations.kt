package app.hexavore.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.component.DraftTextField
import app.hexavore.core.designsystem.theme.Spacing

/**
 * « Restaurer remplace tout », demandé avant le sélecteur. Il dit aussi que la copie de
 * sécurité est prise juste avant.
 */
@Composable
internal fun RestoreWarningDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_restore_confirm_title)) },
        text = { Text(stringResource(R.string.backup_restore_confirm_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag(SettingsTestTags.DIALOG_CONFIRM)) {
                Text(stringResource(R.string.backup_restore_confirm_accept))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag(SettingsTestTags.DIALOG_CANCEL)) {
                Text(stringResource(R.string.backup_cancel))
            }
        },
    )
}

/** « Revenir à l'état d'avant ? » : l'état quitté devient à son tour la copie de sécurité. */
@Composable
internal fun UndoWarningDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_undo_confirm_title)) },
        text = { Text(stringResource(R.string.backup_undo_confirm_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag(SettingsTestTags.DIALOG_CONFIRM)) {
                Text(stringResource(R.string.backup_undo_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag(SettingsTestTags.DIALOG_CANCEL)) {
                Text(stringResource(R.string.backup_cancel))
            }
        },
    )
}

/**
 * « Effacer toutes mes données », en écrivant le mot : le seul geste sans retour du projet,
 * et taper un mot oblige à lire. Casse et espaces de bord ignorés.
 */
@Composable
internal fun EraseConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val word = stringResource(R.string.backup_erase_word)
    var typed by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_erase_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    text = stringResource(R.string.backup_erase_confirm_body, word),
                    style = MaterialTheme.typography.bodyMedium,
                )
                DraftTextField(
                    initial = "",
                    onValueChange = { typed = it },
                    label = word,
                    modifier = Modifier.fillMaxWidth().testTag(SettingsTestTags.ERASE_WORD),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = typed.matches(word),
                modifier = Modifier.testTag(SettingsTestTags.DIALOG_CONFIRM),
            ) {
                Text(stringResource(R.string.backup_erase_confirm_accept))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag(SettingsTestTags.DIALOG_CANCEL)) {
                Text(stringResource(R.string.backup_cancel))
            }
        },
    )
}

/** Le mot est-il écrit, sans casse ni espaces de bord ? */
internal fun String.matches(word: String): Boolean = trim().equals(word, ignoreCase = true)
