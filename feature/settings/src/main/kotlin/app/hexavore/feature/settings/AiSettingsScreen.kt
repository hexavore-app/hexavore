package app.hexavore.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.ScreenTopBar
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.ProviderStatus

/**
 * L'écran des fournisseurs. Une clé acceptée le referme ; la confirmation s'affiche sur
 * l'écran où l'on revient.
 */
@Composable
internal fun AiSettingsRoute(
    onClose: () -> Unit,
    onGetKey: (AiProvider) -> Unit,
    onValidated: () -> Unit,
    viewModel: AiSettingsViewModel = hiltViewModel(),
    modes: AnalysisModesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val modesState by modes.uiState.collectAsStateWithLifecycle()

    // Consommee avant la navigation : un retour ne doit pas repartir.
    if (state.validated) {
        LaunchedEffect(Unit) {
            viewModel.onValidationShown()
            onValidated()
        }
    }

    AiSettingsScreen(
        state = state,
        modes = modesState,
        actions = remember(viewModel, onClose, onGetKey) {
            AiSettingsActions(
                onOpen = viewModel::onOpen,
                onKey = viewModel::onKey,
                onModel = viewModel::onModel,
                onBaseUrl = viewModel::onBaseUrl,
                onReveal = viewModel::onReveal,
                onValidate = viewModel::onValidate,
                onValidationShown = viewModel::onValidationShown,
                onGetKey = onGetKey,
                onClose = onClose,
            )
        },
    )
}

/**
 * Une carte par fournisseur, une seule dépliée, sous une introduction qui dit où partent
 * les données.
 */
@Composable
internal fun AiSettingsScreen(
    state: AiSettingsUiState,
    actions: AiSettingsActions,
    modes: ModesUiState = ModesUiState(),
) {
    Scaffold(
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.ai_title),
                onClose = actions.onClose,
                closeLabel = stringResource(R.string.ai_close),
            )
        },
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
                text = stringResource(R.string.ai_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FreeTierBanner()

            state.rows.forEach { row ->
                ProviderCard(
                    row = row,
                    open = row.provider == state.open,
                    form = state.form,
                    check = state.check,
                    inUse = state.inUse,
                    actions = actions,
                )
            }

            DeepAnalysisCard(available = modes.toolingAvailable)

            UsageCounter(state.usage)

            // De l'air sous la derniere carte.
            Spacer(modifier = Modifier.padding(bottom = Spacing.xl))
        }
    }
}

/**
 * « C'est gratuit », seul dans une carte, en nommant le fournisseur. Elle disparaît si
 * `AiProvider.free` change.
 */
@Composable
private fun FreeTierBanner() {
    val free = AiProvider.entries.firstOrNull { it.free && it.status != ProviderStatus.SUSPENDED } ?: return

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                text = stringResource(R.string.ai_free_title, free.displayName),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = stringResource(R.string.ai_free_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun ProviderCard(
    row: ProviderRow,
    open: Boolean,
    form: ProviderForm,
    check: KeyCheck,
    inUse: Boolean,
    actions: AiSettingsActions,
) {
    Card(modifier = Modifier.fillMaxWidth().testTag(SettingsTestTags.provider(row.provider))) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // Une carte en reserve ne se deplie pas.
                .then(
                    if (row.suspended) {
                        Modifier
                    } else {
                        Modifier.clickable(role = Role.Button) { actions.onOpen(row.provider) }
                    },
                )
                .alpha(if (row.suspended) SUSPENDED_ALPHA else 1f)
                .padding(Spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            ProviderHeader(row)

            if (open && !row.suspended) {
                ProviderEditor(row.provider, form, check, inUse, actions)
            }
        }
    }
}

/**
 * Le nom, l'étoile s'il est recommandé, et « Bientôt disponible » pour une carte en
 * réserve, estompée. La raison est dans [AiProvider][app.hexavore.domain.ai.AiProvider].
 */
@Composable
private fun ProviderHeader(row: ProviderRow) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = row.provider.displayName,
            style = MaterialTheme.typography.titleMedium,
        )
        if (row.provider.recommended) {
            RecommendedBadge(modifier = Modifier.padding(start = Spacing.sm))
        }
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = stringResource(row.statusRes),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

/** L'étoile du recommandé : une forme et un mot. */
@Composable
private fun RecommendedBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(Spacing.sm))
            .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.Star,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(BadgeIconSize),
        )
        Text(
            text = stringResource(R.string.ai_provider_recommended),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(start = Spacing.xs),
        )
    }
}

private val BadgeIconSize: Dp = 14.dp

private val ProviderRow.statusRes: Int
    get() = when {
        suspended -> R.string.ai_provider_soon
        active -> R.string.ai_active
        configured -> R.string.ai_configured
        else -> R.string.ai_not_configured
    }

/** Lisible, mais en retrait. */
private const val SUSPENDED_ALPHA = 0.45f

/**
 * L'analyse approfondie : une carte qui dit si le fournisseur actif sait appeler des
 * outils. Elle se fait alors d'office.
 */
@Composable
private fun DeepAnalysisCard(available: Boolean) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ai_deep_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.ai_deep_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (!available) {
                Text(
                    text = stringResource(R.string.ai_deep_unavailable),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
