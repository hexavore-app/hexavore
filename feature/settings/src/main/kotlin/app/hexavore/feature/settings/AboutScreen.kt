package app.hexavore.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.NewsCarousel
import app.hexavore.core.designsystem.component.ScreenTopBar
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.opening.Novelty
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.core.designsystem.R as DesignStrings

/**
 * Ce qu'est l'application et ce qu'elle doit à d'autres : la politique de confidentialité
 * (Google Play la veut atteignable dans l'application), l'avertissement médical, la
 * provenance des données (Licence Ouverte de l'Anses, ODbL d'Open Food Facts), les licences
 * de l'APK. Seule la MIT est reproduite : elle l'exige.
 */
@Composable
internal fun AboutRoute(onClose: () -> Unit, appearance: AppearanceViewModel = hiltViewModel()) {
    val state by appearance.uiState.collectAsStateWithLifecycle()
    AboutScreen(
        version = BuildConfig.VERSION_LABEL,
        onClose = onClose,
        growth = state.growthKind,
        onGrowth = appearance::onGrowthKind,
    )
}

@Composable
internal fun AboutScreen(
    version: String,
    onClose: () -> Unit,
    growth: GrowthKind = GrowthKind.PLANT,
    onGrowth: (GrowthKind) -> Unit = {},
) {
    val barre = remember { SnackbarHostState() }
    val ouvrir = rememberLinkOpener(barre)
    val politique = stringResource(R.string.about_privacy_url)

    Scaffold(
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.settings_about_title),
                onClose = onClose,
                closeLabel = stringResource(R.string.about_close),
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
            Identity(version)
            NewsCard(growth, onGrowth)
            // La confidentialite en premier.
            LinkCard(
                title = stringResource(R.string.about_privacy_title),
                address = politique,
                detail = stringResource(R.string.about_privacy_body),
            ) { ouvrir(politique) }
            Disclaimer()
            Sources(onOpen = ouvrir)
            Licences(onOpen = ouvrir)
        }
    }
}

/** Le nom, la version, et ce que l'application promet en une ligne. */
@Composable
private fun Identity(version: String) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(R.string.about_app_name),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.about_version, version),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.about_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * La girouette, à revoir : les nouveautés de la dernière version qui en a, celles que
 * l'accueil a montrées après la mise à jour.
 */
@Composable
private fun NewsCard(growth: GrowthKind, onGrowth: (GrowthKind) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth().testTag(SettingsTestTags.ABOUT_NEWS)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { open = true }
                .padding(Spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(text = stringResource(R.string.about_news_title), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(R.string.about_news_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (open) {
        NewsCarousel(
            novelties = Novelty.latest(),
            stage = SHOWN_STAGE,
            chosen = growth,
            onChoose = onGrowth,
            onClose = { open = false },
        )
    }
}

/** L'avertissement médical, le même mot pour mot que celui de l'onboarding. */
@Composable
private fun Disclaimer() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(Spacing.cardPadding),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            // Muette : la phrase juste a cote dit tout.
            Icon(imageVector = Icons.Filled.Info, contentDescription = null)
            Text(
                text = stringResource(DesignStrings.string.ds_medical_disclaimer),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** D'où viennent les valeurs, dans les formulations que les licences demandent. */
@Composable
private fun Sources(onOpen: (String) -> Unit) {
    Intertitle(stringResource(R.string.about_sources_title))
    LinkCard(
        title = stringResource(R.string.about_ciqual_title),
        address = CIQUAL_URL,
        detail = stringResource(R.string.about_ciqual_body),
    ) { onOpen(CIQUAL_URL) }
    LinkCard(
        title = stringResource(R.string.about_off_title),
        address = OFF_URL,
        detail = stringResource(R.string.about_off_body),
    ) { onOpen(OFF_URL) }
}

/** Les licences de ce que l'APK embarque. Une bibliothèque qui entre ou sort se déclare ici. */
@Composable
private fun Licences(onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val mit = remember(context) {
        context.resources.openRawResource(R.raw.licence_calendar_mit).bufferedReader().use { it.readText() }
    }

    Intertitle(stringResource(R.string.about_licences_title))
    LinkCard(
        title = stringResource(R.string.about_app_name),
        address = GPL_URL,
        detail = stringResource(R.string.about_licence_app_body),
    ) { onOpen(GPL_URL) }
    LinkCard(
        title = stringResource(R.string.about_licence_inter_title),
        address = OFL_URL,
        detail = stringResource(R.string.about_licence_inter_body),
    ) { onOpen(OFL_URL) }
    LinkCard(
        title = stringResource(R.string.about_licence_apache_title),
        address = APACHE_URL,
        detail = stringResource(R.string.about_licence_apache_body),
    ) { onOpen(APACHE_URL) }
    LinkCard(
        title = stringResource(R.string.about_licence_desugar_title),
        address = DESUGAR_URL,
        detail = stringResource(R.string.about_licence_desugar_body),
    ) { onOpen(DESUGAR_URL) }
    LinkCard(
        title = stringResource(R.string.about_licence_calendar_title),
        address = CALENDAR_URL,
        detail = stringResource(R.string.about_licence_calendar_body),
    ) { onOpen(CALENDAR_URL) }
    Text(
        text = mit,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Un intertitre, annoncé comme tel. */
@Composable
private fun Intertitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = Spacing.sm).semantics { heading() },
    )
}

private const val CIQUAL_URL = "https://ciqual.anses.fr"
private const val OFF_URL = "https://world.openfoodfacts.org"
private const val GPL_URL = "$GITHUB_URL/blob/main/LICENSE"
private const val OFL_URL = "https://openfontlicense.org"
private const val APACHE_URL = "https://www.apache.org/licenses/LICENSE-2.0"
private const val DESUGAR_URL = "https://github.com/google/desugar_jdk_libs/blob/master/LICENSE"
private const val CALENDAR_URL = "https://github.com/kizitonwose/calendar/blob/main/LICENSE.md"

/** Revue depuis « À propos », la girouette montre ce qui pousse bien avancé. */
private const val SHOWN_STAGE = 5
