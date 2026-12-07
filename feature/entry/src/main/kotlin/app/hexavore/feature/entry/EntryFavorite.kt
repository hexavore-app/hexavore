package app.hexavore.feature.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.hexavore.core.designsystem.component.DraftTextField
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.nutrition.Macro

/**
 * L'étoile du favori : une icône teintée ou éteinte (`material-icons-core` n'a pas
 * `StarBorder`), et `stateDescription` pour TalkBack.
 */
@Composable
internal fun FavoriteStar(favorite: Boolean, onToggle: () -> Unit) {
    val marked = stringResource(R.string.entry_favorite_on)
    val unmarked = stringResource(R.string.entry_favorite_off)

    IconButton(
        onClick = onToggle,
        modifier = Modifier.semantics {
            role = Role.Switch
            stateDescription = if (favorite) marked else unmarked
        },
    ) {
        Icon(
            imageVector = Icons.Filled.Star,
            contentDescription = stringResource(R.string.entry_favorite),
            tint = if (favorite) {
                NeonTheme.macros[Macro.CALORIES].base
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

/**
 * La boîte qui demande son nom au favori. Un nom proposé, modifiable. Un nom pris laisse la
 * boîte ouverte avec lui ; la réponse revient par l'état.
 */
@Composable
internal fun FavoriteNameDialog(
    proposal: String,
    nameTaken: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(proposal) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.entry_favorite_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    text = stringResource(R.string.entry_favorite_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                DraftTextField(
                    initial = proposal,
                    onValueChange = { name = it },
                    label = stringResource(R.string.entry_favorite_name),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (nameTaken) {
                    Text(
                        text = stringResource(R.string.entry_favorite_name_taken),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank(),
            ) {
                Text(stringResource(R.string.entry_favorite_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.entry_favorite_cancel)) }
        },
    )
}
