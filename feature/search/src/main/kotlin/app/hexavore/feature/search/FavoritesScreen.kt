package app.hexavore.feature.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.DraftTextField
import app.hexavore.core.designsystem.component.NeonButton
import app.hexavore.core.designsystem.component.menuEntry
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.diary.FavoriteDish
import app.hexavore.domain.diary.FavoriteDishId

/** La liste des plats favoris, branchée sur le graphe d'injection. */
@Composable
internal fun FavoritesRoute(
    onPick: (FavoriteDishId) -> Unit,
    onEdit: (FavoriteDishId) -> Unit,
    onClose: () -> Unit,
    viewModel: FavoritesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    FavoritesScreen(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onPick = onPick,
        onEdit = onEdit,
        onDelete = viewModel::onDelete,
        onClose = onClose,
    )
}

/**
 * Choisir un favori pour le rejouer : l'écran de validation s'ouvre prérempli et
 * modifiable. Un appui long ouvre « Modifier » et « Supprimer ».
 */
@Composable
internal fun FavoritesScreen(
    state: FavoritesUiState,
    onQueryChange: (String) -> Unit,
    onPick: (FavoriteDishId) -> Unit,
    onEdit: (FavoriteDishId) -> Unit,
    onDelete: (FavoriteDishId) -> Unit,
    onClose: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // Hors de l'heure et de la barre de geste.
                .safeDrawingPadding()
                .padding(horizontal = Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                text = stringResource(R.string.favorites_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = Spacing.lg),
            )

            when (state) {
                FavoritesUiState.Loading -> Unit
                FavoritesUiState.Error -> Body(stringResource(R.string.favorites_error), SearchTestTags.FAVORITES_ERROR)
                is FavoritesUiState.Content -> {
                    DraftTextField(
                        initial = state.query,
                        onValueChange = onQueryChange,
                        label = stringResource(R.string.favorites_search),
                        modifier = Modifier.fillMaxWidth().testTag(SearchTestTags.FAVORITES_QUERY),
                    )
                    FavoriteList(state, onPick, onEdit, onDelete)
                }
            }

            NeonButton(
                text = stringResource(R.string.favorites_close),
                onClick = onClose,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(SearchTestTags.FAVORITES_CLOSE)
                    .padding(bottom = Spacing.md),
            )
        }
    }
}

@Composable
private fun ColumnScope.FavoriteList(
    state: FavoritesUiState.Content,
    onPick: (FavoriteDishId) -> Unit,
    onEdit: (FavoriteDishId) -> Unit,
    onDelete: (FavoriteDishId) -> Unit,
) {
    if (state.favorites.isEmpty()) {
        // Une liste vide dit quoi faire, et distingue « rien ne correspond » de « aucun
        // favori ».
        Body(
            stringResource(if (state.filteredOut) R.string.favorites_none_matching else R.string.favorites_empty),
            if (state.filteredOut) SearchTestTags.FAVORITES_NONE_MATCHING else SearchTestTags.FAVORITES_EMPTY,
        )
        return
    }

    LazyColumn(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        items(items = state.favorites, key = { it.id.value }) { favorite ->
            FavoriteRow(
                favorite = favorite,
                onPick = { onPick(favorite.id) },
                onEdit = { onEdit(favorite.id) },
                onDelete = { onDelete(favorite.id) },
            )
        }
    }
}

/** Le nom, puis les aliments : pas de total, qui peut avoir bougé depuis. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteRow(favorite: FavoriteDish, onPick: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val contents = favorite.components.joinToString(separator = ", ") { it.name }
    var menuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(SearchTestTags.favorite(favorite.id))
            .minimumInteractiveComponentSize()
            .combinedClickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.favorites_pick),
                onLongClickLabel = stringResource(R.string.favorites_menu),
                onLongClick = { menuOpen = true },
                onClick = onPick,
            )
            .semantics(mergeDescendants = true) { contentDescription = "${favorite.name}. $contents" }
            .padding(vertical = Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FavoriteMenu(
            expanded = menuOpen,
            onDismiss = { menuOpen = false },
            onEdit = onEdit,
            onDelete = onDelete,
        )
        Text(
            text = favorite.name,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = contents,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Body(text: String, tag: String) {
    Text(
        text = text,
        modifier = Modifier.testTag(tag),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Les gestes de l'appui long. « Modifier » ouvre la validation sur le favori lui-même.
 * Supprimer sans confirmation : un favori est un modèle, aucun repas ne se perd.
 */
@Composable
private fun FavoriteMenu(expanded: Boolean, onDismiss: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            modifier = Modifier.testTag(SearchTestTags.FAVORITE_EDIT).menuEntry(),
            text = { Text(stringResource(R.string.favorites_menu_edit)) },
            onClick = {
                onDismiss()
                onEdit()
            },
        )
        DropdownMenuItem(
            modifier = Modifier.testTag(SearchTestTags.FAVORITE_DELETE).menuEntry(),
            text = { Text(stringResource(R.string.favorites_menu_delete)) },
            onClick = {
                onDismiss()
                onDelete()
            },
        )
    }
}
