package app.hexavore.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.component.ScreenTopBar
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.opening.STORE_LISTING
import app.hexavore.domain.report.REPORT_ADDRESS

/**
 * Où écrire et où regarder : le dépôt, le site, l'adresse, la fiche du Play Store.
 * L'adresse vient du domaine (celle du signalement). `LocalUriHandler` pour les quatre ;
 * [rememberLinkOpener] dit quand rien ne sait ouvrir.
 */
@Composable
internal fun ContactRoute(onClose: () -> Unit) {
    ContactScreen(onClose = onClose)
}

@Composable
internal fun ContactScreen(onClose: () -> Unit) {
    val barre = remember { SnackbarHostState() }
    val ouvrir = rememberLinkOpener(barre)

    Scaffold(
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.settings_contact_title),
                onClose = onClose,
                closeLabel = stringResource(R.string.settings_close),
            )
        },
        snackbarHost = { SnackbarHost(barre) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        ) {
            Text(
                text = stringResource(R.string.settings_contact_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LinkCard(stringResource(R.string.settings_contact_site), SITE_URL) { ouvrir(SITE_URL) }
            LinkCard(stringResource(R.string.settings_contact_github), GITHUB_URL) { ouvrir(GITHUB_URL) }
            LinkCard(stringResource(R.string.settings_contact_mail), REPORT_ADDRESS) {
                ouvrir("mailto:$REPORT_ADDRESS")
            }
            LinkCard(stringResource(R.string.settings_contact_rate), STORE_LISTING) { ouvrir(STORE_LISTING) }
        }
    }
}

internal const val SITE_URL = "https://hexavore.app"
internal const val GITHUB_URL = "https://github.com/hexavore-app/hexavore"
