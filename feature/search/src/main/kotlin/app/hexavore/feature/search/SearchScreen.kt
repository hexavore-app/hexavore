package app.hexavore.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.NeonButton
import app.hexavore.core.designsystem.component.NeonButtonStyle
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodFilter
import app.hexavore.domain.food.FoodId

/** L'écran de recherche, branché sur le graphe d'injection. */
@Composable
internal fun SearchRoute(
    onPick: (FoodId) -> Unit,
    onManualEntry: (String) -> Unit,
    onClose: () -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val picked by viewModel.picked.collectAsStateWithLifecycle()
    val deletion by viewModel.deletion.collectAsStateWithLifecycle()
    val remote by viewModel.remote.collectAsStateWithLifecycle()

    // La fiche est versee au catalogue avant de partir : sinon son identifiant provisoire
    // ne designe rien.
    LaunchedEffect(picked) {
        val id = picked ?: return@LaunchedEffect
        viewModel.onPickHandled()
        onPick(id)
    }

    SearchScreen(
        state = state,
        query = query,
        filter = filter,
        remote = remote,
        actions = remember(viewModel, onManualEntry, onClose) {
            SearchActions(
                onQueryChange = viewModel::onQueryChange,
                onPick = viewModel::onPick,
                onToggleFavorite = viewModel::onToggleFavorite,
                onDelete = viewModel::onDeleteRequested,
                onToggleCategory = viewModel::onToggleCategory,
                onToggleTrait = viewModel::onToggleTrait,
                onManualEntry = onManualEntry,
                onSearchRemotely = viewModel::onSearchRemotely,
                onClose = onClose,
            )
        },
    )

    deletion?.let {
        DeleteConfirmation(
            deletion = it,
            onConfirm = viewModel::onDeleteConfirmed,
            onDismiss = viewModel::onDeleteCancelled,
        )
    }
}

/**
 * La recherche, sans état, seul point d'entrée d'une saisie (la saisie manuelle y est
 * permanente). Le champ tient son texte : un aller-retour par un `StateFlow` ferait reculer
 * le curseur.
 */
@Composable
internal fun SearchScreen(
    state: SearchUiState,
    query: String,
    filter: FoodFilter,
    remote: RemoteSearch,
    actions: SearchActions,
    modifier: Modifier = Modifier,
) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            QueryField(actions.onQueryChange)

            // Le bandeau reste dans les cinq etats.
            FilterBand(filter, actions)

            Box(modifier = Modifier.weight(1f)) {
                when (state) {
                    is SearchUiState.Shortcuts -> Shortcuts(state, actions)
                    SearchUiState.Searching -> LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().testTag(SearchTestTags.SEARCHING),
                    )
                    is SearchUiState.Results -> FoodList(state.foods, remote, actions)
                    is SearchUiState.Empty -> NoResult(state.query, remote, actions)
                    SearchUiState.Error -> ReadFailed(actions.onClose)
                }
            }

            if (state != SearchUiState.Error) ManualEntry(state, query, actions.onManualEntry)
        }
    }
}

/** La saisie manuelle, toujours à l'image, en bouton plein quand rien n'est trouvé. */
@Composable
private fun ManualEntry(state: SearchUiState, query: String, onManualEntry: (String) -> Unit) {
    // Nommee seulement s'il y a un nom (un parcours de rayon n'en a pas).
    val named = state is SearchUiState.Empty && query.isNotBlank()
    NeonButton(
        text = if (named) {
            stringResource(R.string.search_manual_entry_named, query.trim())
        } else {
            stringResource(R.string.search_manual_entry)
        },
        onClick = { onManualEntry(query.trim()) },
        modifier = Modifier
            .fillMaxWidth()
            .testTag(SearchTestTags.MANUAL_ENTRY)
            .padding(bottom = Spacing.md),
        style = if (named) NeonButtonStyle.FILLED else NeonButtonStyle.OUTLINED,
    )
}

/** Le champ, focalisé et clavier ouvert dès l'ouverture. */
@Composable
private fun QueryField(onQueryChange: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) { focus.requestFocus() }

    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            onQueryChange(it)
        },
        label = { Text(stringResource(R.string.search_field_label)) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(SearchTestTags.QUERY)
            .focusRequester(focus),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            imeAction = ImeAction.Search,
        ),
    )
}

@Composable
private fun Shortcuts(state: SearchUiState.Shortcuts, actions: SearchActions) {
    if (state.recent.isEmpty() && state.favorites.isEmpty()) {
        Empty(
            tag = SearchTestTags.FIRST_TIME,
            title = stringResource(R.string.search_first_title),
            body = stringResource(R.string.search_first_body),
        )
        return
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (state.favorites.isNotEmpty()) {
            item(key = "favoris") { SectionTitle(stringResource(R.string.search_favorites)) }
            items(state.favorites, key = { "fav-" + it.id.value }) { FoodRow(it, actions) }
        }
        if (state.recent.isNotEmpty()) {
            item(key = "recents") { SectionTitle(stringResource(R.string.search_recent)) }
            items(state.recent, key = { "rec-" + it.id.value }) { FoodRow(it, actions) }
        }
    }
}

@Composable
private fun FoodList(foods: List<Food>, remote: RemoteSearch, actions: SearchActions) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        items(foods, key = { it.id.value }) { FoodRow(it, actions) }
        remoteSection(remote, actions)
    }
}

@Composable
private fun NoResult(query: String, remote: RemoteSearch, actions: SearchActions) {
    // Une liste : la ligne Open Food Facts se pose dessous.
    LazyColumn(
        modifier = Modifier.testTag(SearchTestTags.NO_RESULT),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        item {
            Text(
                text = if (query.isBlank()) {
                    stringResource(R.string.search_no_result_filtered)
                } else {
                    stringResource(R.string.search_no_result, query)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        remoteSection(remote, actions)
    }
}

@Composable
private fun ReadFailed(onClose: () -> Unit) {
    Column(
        modifier = Modifier.testTag(SearchTestTags.READ_FAILED),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text(
            text = stringResource(R.string.search_error_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.error,
        )
        Text(
            text = stringResource(R.string.search_error_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NeonButton(
            text = stringResource(R.string.search_close),
            onClick = onClose,
            modifier = Modifier.testTag(SearchTestTags.CLOSE),
        )
    }
}

@Composable
private fun Empty(tag: String, title: String, body: String) {
    Column(modifier = Modifier.testTag(tag), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Spacing.sm),
    )
}
