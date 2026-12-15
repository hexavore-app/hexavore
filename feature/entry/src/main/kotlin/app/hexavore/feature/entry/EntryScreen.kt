package app.hexavore.feature.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.CameraRefusedDialog
import app.hexavore.core.designsystem.component.NeonButton
import app.hexavore.core.designsystem.component.NeonButtonAvailability
import app.hexavore.core.designsystem.component.NeonButtonStyle
import app.hexavore.core.designsystem.component.rememberHaptics
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.core.media.rememberMealCapture
import app.hexavore.domain.diary.DraftImpact
import app.hexavore.domain.diary.DraftLineId
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.nutrition.Macro
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs
import kotlin.math.roundToInt

/** L'écran de validation, branché sur le graphe d'injection. */
@Composable
internal fun EntryRoute(
    pickedFood: FoodId?,
    onPickedFoodHandled: () -> Unit,
    onAddFood: () -> Unit,
    onClose: () -> Unit,
    viewModel: EntryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Enregistre : l'ecran se referme, sur l'etat atteint et non l'intention.
    LaunchedEffect(state) {
        if (state is EntryUiState.Saved) onClose()
    }

    // La cle est videe avant l'ajout : un retour ne rajoute pas la ligne.
    LaunchedEffect(pickedFood) {
        val id = pickedFood ?: return@LaunchedEffect
        onPickedFoodHandled()
        viewModel.onFoodPicked(id)
    }

    // Appareil photo et galerie, comme sur l'ecran d'analyse. Un refus definitif de la
    // camera se dit.
    var cameraRefused by rememberSaveable { mutableStateOf(false) }
    val capture = rememberMealCapture(onJpeg = viewModel::onPhotoChosen, onCameraRefused = { cameraRefused = true })
    if (cameraRefused) CameraRefusedDialog(onDismiss = { cameraRefused = false })

    EntryScreen(
        state = state,
        actions = remember(viewModel, onAddFood, onClose, capture) {
            EntryActions(
                onLineEdit = viewModel::onLineEdit,
                onAddFood = onAddFood,
                onRemoveLine = viewModel::onRemoveLine,
                onSave = viewModel::onSave,
                onTitle = viewModel::onTitle,
                onMoment = viewModel::onMoment,
                onNaming = viewModel.favorite::propose,
                onDismissNaming = viewModel.favorite::dismiss,
                onFavorite = viewModel.favorite::save,
                onUnfavorite = viewModel.favorite::remove,
                onRemovePhoto = viewModel::onRemovePhoto,
                onShootPhoto = capture.shoot,
                onPickPhoto = capture.pick,
                onReport = viewModel.filing::report,
                onCopyTo = viewModel.filing::copyTo,
                onCopyShown = viewModel.filing::copyShown,
                onReportFailureShown = viewModel.filing::reportFailureShown,
                onDelete = viewModel.filing::delete,
                onAskRevision = viewModel.revision::ask,
                onRevise = viewModel.revision::revise,
                onDismissRevision = viewModel.revision::dismiss,
                onUndoRevision = viewModel.revision::undo,
                onRetry = viewModel::onRetry,
                onClose = onClose,
            )
        },
    )
}

/**
 * L'écran de validation, sans état. Il ignore la provenance de ce qu'il montre : seuls le
 * brouillon et la pastille changent d'un mode à l'autre.
 */
@Composable
internal fun EntryScreen(state: EntryUiState, actions: EntryActions, modifier: Modifier = Modifier) {
    // Rien de peint pendant l'ouverture : l'ecran quitte reste visible dessous.
    if (state == EntryUiState.Loading) {
        DraftOpening()
        return
    }
    Surface(color = MaterialTheme.colorScheme.background, modifier = modifier.fillMaxSize()) {
        when (state) {
            // Rien a montrer.
            EntryUiState.Loading -> Unit
            EntryUiState.Saved -> Unit
            EntryUiState.Unavailable -> UnavailableDish(actions.onClose)
            is EntryUiState.Error -> WriteFailed(actions.onRetry, actions.onClose)
            is EntryUiState.Content -> DraftEditor(state, actions)
        }
    }
}

/**
 * Le brouillon et sa barre d'actions, qui flotte au-dessus de la liste. La réserve sous la
 * liste est mesurée : la barre grandit avec la police.
 */
@Composable
private fun DraftEditor(state: EntryUiState.Content, actions: EntryActions) {
    val dateFormatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL) }
    val density = LocalDensity.current
    var actionsHeightPx by remember { mutableIntStateOf(0) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // La ligne designee au dernier appui, marquee jusqu'au prochain essai.
    var flagged by remember { mutableStateOf<DraftLineId?>(null) }
    val arrival = rememberLineArrival(proposal = state.reportable, lines = state.form.lines.size)

    val onIncomplete = rememberMissingFieldGuide(
        lines = state.form.lines,
        listState = listState,
        snackbarHostState = snackbarHostState,
        scope = scope,
        onFlag = { flagged = it },
    )

    AnnonceLaCopie(state.copiedTo, dateFormatter, snackbarHostState, actions.onCopyShown)
    AnnonceLEchecDuSignalement(state.reportFailed, snackbarHostState, actions.onReportFailureShown)
    DiscardGuard(state, onDiscard = actions.onClose)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            contentPadding = PaddingValues(bottom = with(density) { actionsHeightPx.toDp() }),
        ) {
            draftContent(state, actions, DraftMarks(dateFormatter, flagged, arrival))
        }

        DraftActions(
            state = state,
            actions = actions,
            onIncomplete = onIncomplete,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { actionsHeightPx = it.height },
        )

        // Au-dessus de la barre d'actions, pas dessous.
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = with(density) { actionsHeightPx.toDp() }),
        )
    }
}

/**
 * Ce que le défilement marque en plus du brouillon.
 *
 * @param flagged la ligne dont un champ manque, désignée au dernier appui sur
 *   « Enregistrer ».
 * @param arrival les lignes d'une proposition, qui sortent de la photo.
 */
private class DraftMarks(val dateFormatter: DateTimeFormatter, val flagged: DraftLineId?, val arrival: LineArrival)

/** L'ordre du défilement. */
private fun LazyListScope.draftContent(state: EntryUiState.Content, actions: EntryActions, marks: DraftMarks) {
    val arrival = marks.arrival
    item(key = "en-tete") {
        DraftHeader(state, actions, marks.dateFormatter)
    }

    // La photo, toujours proposee (un cadre vide permet d'en ajouter), sauf sur un favori,
    // qui ne range aucune image.
    if (!state.editingFavorite) {
        item(key = "photo") {
            DraftPhoto(
                photo = state.photo,
                revision = state.photoRevision,
                onShoot = actions.onShootPhoto,
                onPick = actions.onPickPhoto,
                onRemove = actions.onRemovePhoto,
                modifier = if (state.photo != null) Modifier.arrivalSource(arrival) else Modifier,
            )
        }
    }

    // Seulement sur une proposition pas encore enregistree.
    if (state.reportable) {
        item(key = "reprise") {
            RevisionCard(
                state = state,
                actions = actions,
                modifier = if (state.photo == null) Modifier.arrivalSource(arrival) else Modifier,
            )
        }
    }

    // Pas de balayage dans un formulaire : il supprimait des lignes en faisant defiler.
    itemsIndexed(items = state.form.lines, key = { _, line -> line.id.value }) { index, line ->
        LineEditor(
            line = line,
            actions = actions,
            units = state.units,
            flagged = line.missing.takeIf { line.id == marks.flagged },
            modifier = Modifier.arriving(arrival, index),
        )
    }

    item(key = "pied") {
        DraftFooter(state, actions, arrival)
    }
}

/** Ce qui reste dans le défilement : ajouter une ligne, et le poids de la saisie. */
@Composable
private fun DraftFooter(state: EntryUiState.Content, actions: EntryActions, arrival: LineArrival) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        NeonButton(
            text = stringResource(R.string.entry_add_line),
            onClick = actions.onAddFood,
            modifier = Modifier.fillMaxWidth().testTag(EntryTestTags.ADD_LINE),
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        state.impact?.let { Totals(it, counted = arrival.counted()) }
    }
}

/**
 * Les deux issues de l'écran. Le bouton incomplet répond par une barre qui dit ce qui
 * manque. « Annuler » ne demande rien ; le retour du système, si ([DiscardGuard]).
 */
@Composable
private fun DraftActions(
    state: EntryUiState.Content,
    actions: EntryActions,
    onIncomplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    Surface(color = MaterialTheme.colorScheme.background, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(horizontal = Spacing.screenMargin, vertical = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                NeonButton(
                    text = stringResource(R.string.entry_cancel),
                    onClick = actions.onClose,
                    modifier = Modifier.weight(1f).testTag(EntryTestTags.CANCEL),
                    availability = if (state.saving) {
                        NeonButtonAvailability.DISABLED
                    } else {
                        NeonButtonAvailability.AVAILABLE
                    },
                )
                NeonButton(
                    // Vide, le plat relu se supprime, et le bouton le dit.
                    text = stringResource(
                        when {
                            state.saving -> R.string.entry_saving
                            state.emptying -> R.string.entry_delete_dish
                            state.editingFavorite -> R.string.entry_save_favorite
                            else -> R.string.entry_save
                        },
                    ),
                    onClick = {
                        if (state.saveable) {
                            haptics.confirm()
                            actions.onSave()
                        } else {
                            onIncomplete()
                        }
                    },
                    modifier = Modifier.weight(1f).testTag(EntryTestTags.SAVE),
                    style = NeonButtonStyle.FILLED,
                    availability = when {
                        // Pendant l'ecriture, desactive.
                        state.saving -> NeonButtonAvailability.DISABLED
                        // Incomplet : grise, mais l'appui dit ce qui manque.
                        !state.saveable -> NeonButtonAvailability.UNAVAILABLE
                        else -> NeonButtonAvailability.AVAILABLE
                    },
                )
            }
        }
    }
}

/**
 * Ce que la saisie pèse et ce qu'il restera. Un dépassement s'affiche en négatif, sans
 * alerte. [counted] : la part du poids déjà comptée, pendant que les lignes arrivent.
 */
@Composable
private fun Totals(impact: DraftImpact, counted: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.entry_total_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.entry_kcal, (impact.draftKcal * counted).roundToInt()),
                style = MaterialTheme.typography.titleMedium,
                color = NeonTheme.macros[Macro.CALORIES].base,
            )
        }
        // Sans objectif, pas de restant.
        impact.remainingKcal?.let { remaining ->
            Text(
                text = stringResource(
                    if (remaining < 0) R.string.entry_over else R.string.entry_remaining,
                    abs(remaining).roundToInt(),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun UnavailableDish(onClose: () -> Unit) {
    Message(
        tag = EntryTestTags.UNAVAILABLE,
        title = stringResource(R.string.entry_unavailable_title),
        body = stringResource(R.string.entry_unavailable_body),
        action = stringResource(R.string.entry_close),
        onAction = onClose,
    )
}

@Composable
private fun WriteFailed(onRetry: () -> Unit, onClose: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(EntryTestTags.WRITE_FAILED)
            .safeDrawingPadding()
            .padding(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text(
            text = stringResource(R.string.entry_error_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.error,
        )
        Text(
            text = stringResource(R.string.entry_error_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NeonButton(
            text = stringResource(R.string.entry_error_retry),
            onClick = onRetry,
            style = NeonButtonStyle.FILLED,
            modifier = Modifier.testTag(EntryTestTags.RETRY),
        )
        NeonButton(
            text = stringResource(R.string.entry_close),
            onClick = onClose,
            modifier = Modifier.testTag(EntryTestTags.CLOSE),
        )
    }
}

@Composable
private fun Message(tag: String, title: String, body: String, action: String, onAction: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(tag)
            .safeDrawingPadding()
            .padding(Spacing.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NeonButton(text = action, onClick = onAction, modifier = Modifier.testTag(EntryTestTags.CLOSE))
    }
}
