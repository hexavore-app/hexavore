package app.hexavore.feature.settings

import androidx.annotation.StringRes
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
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.AnnounceKeyAcceptance
import app.hexavore.core.designsystem.component.NoticeDot
import app.hexavore.core.designsystem.component.ScreenTopBar
import app.hexavore.core.designsystem.component.SparkleGlyph
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.ai.AcceptedKey
import app.hexavore.domain.food.CONTRIBUTION_OFFERED
import app.hexavore.domain.notice.Notice

/**
 * Le hub de réglages. Il emprunte le modèle de l'écran des notifications pour les
 * pastilles.
 */
@Composable
internal fun SettingsHubRoute(
    sections: SettingsSections,
    onClose: () -> Unit,
    viewModel: NoticeSettingsViewModel = hiltViewModel(),
    acceptance: KeyAcceptanceViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val accepted by acceptance.accepted.collectAsStateWithLifecycle()

    SettingsHubScreen(
        sections = sections,
        onClose = onClose,
        aiFlagged = state.active.any { it == Notice.AI_NOT_CONFIGURED || it == Notice.AI_KEY_REJECTED },
        keyAccepted = accepted,
        onKeyAcceptedShown = acceptance::onShown,
    )
}

/** Les portes du hub, chacune ouvre un écran. */
@Immutable
internal data class SettingsSections(
    val onOpenProfile: () -> Unit,
    val onOpenAi: () -> Unit,
    val onOpenContribution: () -> Unit,
    val onOpenBackup: () -> Unit,
    val onOpenPhotos: () -> Unit,
    val onOpenNotices: () -> Unit,
    val onOpenAppearance: () -> Unit,
    val onOpenFavorites: () -> Unit,
    val onOpenContact: () -> Unit,
    val onOpenAbout: () -> Unit,
)

@Composable
internal fun SettingsHubScreen(
    sections: SettingsSections,
    onClose: () -> Unit,
    /** La section d'IA porte une pastille : aucune clé ne sert, ou la dernière a été refusée. */
    aiFlagged: Boolean = false,
    /** Non nul quand une clé vient d'être acceptée : la confirmation se lit où l'on revient. */
    keyAccepted: AcceptedKey? = null,
    onKeyAcceptedShown: () -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }

    AnnounceKeyAcceptance(accepted = keyAccepted, host = snackbarHostState, onShown = onKeyAcceptedShown)

    Scaffold(
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.settings_title),
                onClose = onClose,
                closeLabel = stringResource(R.string.settings_close),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // La liste defile : « Contact » tombait sous l'ecran.
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        ) {
            HubSections(sections = sections, aiFlagged = aiFlagged)
        }
    }
}

/** Les entrées, dans l'ordre où l'on va les chercher. */
@Composable
private fun HubSections(sections: SettingsSections, aiFlagged: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards)) {
        SectionCard(
            titleRes = R.string.settings_profile_title,
            icon = Icons.Filled.Person,
            subtitleRes = R.string.settings_profile_subtitle,
            onClick = sections.onOpenProfile,
            tag = SettingsTestTags.SECTION_PROFILE,
        )
        // Les etincelles : l'etoile designe les favoris.
        SectionCard(
            titleRes = R.string.settings_ai_title,
            // Muet, le titre est a cote.
            glyph = { SparkleGlyph(contentDescription = "") },
            subtitleRes = R.string.settings_ai_subtitle,
            onClick = sections.onOpenAi,
            tag = SettingsTestTags.SECTION_AI,
            flagged = aiFlagged,
        )
        SectionCard(
            titleRes = R.string.settings_favorites_title,
            icon = Icons.Filled.Star,
            subtitleRes = R.string.settings_favorites_subtitle,
            onClick = sections.onOpenFavorites,
            tag = SettingsTestTags.SECTION_FAVORITES,
        )
        ContributionSection(onClick = sections.onOpenContribution)
        SectionCard(
            titleRes = R.string.settings_backup_title,
            icon = Icons.Filled.Lock,
            subtitleRes = R.string.settings_backup_subtitle,
            onClick = sections.onOpenBackup,
            tag = SettingsTestTags.SECTION_BACKUP,
        )
        // Juste apres la sauvegarde : ce qui est garde sur le telephone.
        SectionCard(
            titleRes = R.string.settings_photos_title,
            icon = Icons.Filled.Face,
            subtitleRes = R.string.settings_photos_subtitle,
            onClick = sections.onOpenPhotos,
            tag = SettingsTestTags.SECTION_PHOTOS,
        )
        SectionCard(
            titleRes = R.string.settings_notices_title,
            icon = Icons.Filled.Notifications,
            subtitleRes = R.string.settings_notices_subtitle,
            onClick = sections.onOpenNotices,
            tag = SettingsTestTags.SECTION_NOTICES,
        )
        SectionCard(
            titleRes = R.string.settings_appearance_title,
            icon = Icons.Filled.Settings,
            subtitleRes = R.string.settings_appearance_subtitle,
            onClick = sections.onOpenAppearance,
            tag = SettingsTestTags.SECTION_APPEARANCE,
        )
        ProjectSections(sections)
    }
}

/** Les deux entrées qui ne règlent rien, en dernier. */
@Composable
private fun ProjectSections(sections: SettingsSections) {
    SectionCard(
        titleRes = R.string.settings_contact_title,
        icon = Icons.Filled.MailOutline,
        subtitleRes = R.string.settings_contact_subtitle,
        onClick = sections.onOpenContact,
        tag = SettingsTestTags.SECTION_CONTACT,
    )
    // A propos, la moins ouverte, en dernier.
    SectionCard(
        titleRes = R.string.settings_about_title,
        icon = Icons.Filled.Info,
        subtitleRes = R.string.settings_about_subtitle,
        onClick = sections.onOpenAbout,
        tag = SettingsTestTags.SECTION_ABOUT,
    )
}

/**
 * Open Food Facts, en réserve : aucun envoi réel n'a encore atteint la vraie base. La
 * section revient avec le drapeau.
 */
@Composable
private fun ContributionSection(onClick: () -> Unit) {
    if (!CONTRIBUTION_OFFERED) return

    SectionCard(
        titleRes = R.string.settings_contribution_title,
        icon = Icons.Filled.Share,
        subtitleRes = R.string.settings_contribution_subtitle,
        onClick = onClick,
        tag = SettingsTestTags.SECTION_CONTRIBUTION,
    )
}

/** Une section : son icône (muette), son nom, et ce qu'elle règle. */
@Composable
private fun SectionCard(
    @StringRes titleRes: Int,
    @StringRes subtitleRes: Int,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    /** Le signe, quand `material-icons-core` n'en a pas (les étincelles de l'IA). */
    glyph: (@Composable () -> Unit)? = null,
    flagged: Boolean = false,
    tag: String,
) {
    Card(modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(Spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
                    if (icon != null) {
                        Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    } else {
                        glyph?.invoke()
                    }
                }
                Text(text = stringResource(titleRes), style = MaterialTheme.typography.titleMedium)
                if (flagged) {
                    NoticeDot(
                        label = stringResource(R.string.settings_section_flagged),
                        modifier = Modifier.padding(start = Spacing.sm),
                    )
                }
            }
            Text(
                text = stringResource(subtitleRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
