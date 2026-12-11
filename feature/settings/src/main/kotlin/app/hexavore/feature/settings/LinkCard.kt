package app.hexavore.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.hexavore.core.designsystem.theme.Spacing
import kotlinx.coroutines.launch

/**
 * Une destination hors de l'application : ce que c'est, et l'adresse en toutes lettres (on
 * sait où l'on va, et on peut la recopier).
 */
@Composable
internal fun LinkCard(title: String, address: String, detail: String? = null, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().testTag(SettingsTestTags.link(address))) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(Spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = address,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/**
 * Ouvre une adresse, et dit dans une barre quand aucune application ne la prend (`openUri`
 * lève alors).
 */
@Composable
internal fun rememberLinkOpener(host: SnackbarHostState): (String) -> Unit {
    val liens = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val message = stringResource(R.string.settings_link_unavailable)

    return remember(liens, scope, host, message) {
        { adresse ->
            runCatching { liens.openUri(adresse) }.onFailure {
                scope.launch {
                    // Une seule barre a la fois.
                    host.currentSnackbarData?.dismiss()
                    host.showSnackbar(message)
                }
            }
        }
    }
}
