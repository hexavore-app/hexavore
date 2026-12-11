package app.hexavore.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.ScreenTopBar
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.diary.FavoriteDish
import app.hexavore.domain.diary.FavoriteDishId

/**
 * Les favoris enregistrés. Toucher ouvre l'écran de saisie sur le favori lui-même, où
 * enregistrer le réécrit.
 */
@Composable
internal fun FavoritesSettingsRoute(
    onClose: () -> Unit,
    onEdit: (FavoriteDishId) -> Unit,
    viewModel: FavoritesSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    FavoritesSettingsScreen(state = state, onClose = onClose, onEdit = onEdit)
}

@Composable
internal fun FavoritesSettingsScreen(state: FavoritesUiState, onClose: () -> Unit, onEdit: (FavoriteDishId) -> Unit) {
    Scaffold(
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.settings_favorites_title),
                onClose = onClose,
                closeLabel = stringResource(R.string.settings_close),
            )
        },
    ) { padding ->
        val favoris = (state as? FavoritesUiState.Loaded)?.favorites

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        ) {
            // Rien pendant la lecture : pas de « aucun favori » qui se dement.
            if (favoris == null) return@LazyColumn

            if (favoris.isEmpty()) {
                item { EmptyFavorites() }
            } else {
                items(favoris, key = { it.id.value }) { favori ->
                    FavoriteCard(favori = favori, onClick = { onEdit(favori.id) })
                }
            }
        }
    }
}

/** Le nom et les aliments, énumérés. */
@Composable
private fun FavoriteCard(favori: FavoriteDish, onClick: () -> Unit) {
    val ouvrir = stringResource(R.string.settings_favorites_edit)

    Card(modifier = Modifier.fillMaxWidth().testTag(SettingsTestTags.favorite(favori.id))) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = ouvrir, role = Role.Button, onClick = onClick)
                .padding(Spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(text = favori.name, style = MaterialTheme.typography.titleMedium)
            Text(
                text = favori.components.joinToString { it.name },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Aucun favori : on dit **comment on en fabrique un**, pas qu'il n'y en a pas. */
@Composable
private fun EmptyFavorites() {
    Text(
        text = stringResource(R.string.settings_favorites_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
