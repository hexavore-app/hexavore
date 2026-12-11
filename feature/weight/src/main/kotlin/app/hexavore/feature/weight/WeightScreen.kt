package app.hexavore.feature.weight

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.AdjustmentCard
import app.hexavore.core.designsystem.component.ScreenTopBar
import app.hexavore.core.designsystem.component.menuEntry
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.goal.AdjustmentSuggestion
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.profile.kilogramsToPounds
import app.hexavore.domain.usecase.AdjustmentResponse
import app.hexavore.domain.usecase.TrendPoint
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun WeightRoute(onClose: () -> Unit) {
    val viewModel: WeightViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val suggestion by viewModel.suggestion.collectAsStateWithLifecycle()
    val undoable by viewModel.undoable.collectAsStateWithLifecycle()

    WeightScreen(
        state = state,
        today = viewModel.today(),
        onRecord = viewModel::onRecord,
        onClose = onClose,
        suggestion = suggestion,
        onAdjustment = viewModel::onAdjustment,
        onTrendShown = viewModel::onTrendShown,
        removal = WeighingRemoval(
            pending = undoable,
            onDelete = viewModel::onDelete,
            onUndo = viewModel::onUndo,
            onExpired = viewModel::onUndoExpired,
        ),
    )
}

/** Le journal de poids : la courbe d'abord, puis les pesées. */
@Composable
internal fun WeightScreen(
    state: WeightUiState,
    today: LocalDate,
    onRecord: (LocalDate, Double) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** La correction proposée, ou `null`, en tête. */
    suggestion: AdjustmentSuggestion? = null,
    onAdjustment: (AdjustmentResponse) -> Unit = {},
    /**
     * La case de la tendance, dans la légende de la courbe.
     */
    onTrendShown: (Boolean) -> Unit = {},
    removal: WeighingRemoval = WeighingRemoval(),
) {
    // Garde avec l'ecran.
    var recording by rememberSaveable { mutableStateOf(false) }
    val undoBar = rememberUndoBar(removal)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(undoBar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = {
                recording = true
            }, modifier = Modifier.testTag(WeightTestTags.ADD)) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(
                    text = stringResource(R.string.weight_add),
                    modifier = Modifier.padding(start = Spacing.sm),
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            WeightTitle(onClose)

            suggestion?.let {
                AdjustmentCard(
                    suggestion = it,
                    // Le meme systeme que la liste des pesees en dessous.
                    units = (state as? WeightUiState.Loaded)?.units ?: UnitSystem.METRIC,
                    onAccept = { onAdjustment(AdjustmentResponse.ACCEPT) },
                    onIgnore = { onAdjustment(AdjustmentResponse.IGNORE) },
                    onStop = { onAdjustment(AdjustmentResponse.STOP) },
                )
            }

            when (state) {
                WeightUiState.Loading -> Unit
                WeightUiState.Error -> Unreadable()
                is WeightUiState.Loaded -> Journal(state, onTrendShown, removal.onDelete)
            }
        }
    }

    if (recording) {
        val loaded = state as? WeightUiState.Loaded
        RecordWeightDialog(
            today = today,
            initialKg = loaded?.trend?.latest?.weightKg,
            units = loaded?.units ?: UnitSystem.METRIC,
            heightCm = loaded?.heightCm,
            onConfirm = { date, kg ->
                onRecord(date, kg)
                recording = false
            },
            onDismiss = { recording = false },
        )
    }
}

@Composable
private fun WeightTitle(onClose: () -> Unit) {
    ScreenTopBar(
        title = stringResource(R.string.weight_title),
        onClose = onClose,
        closeLabel = stringResource(R.string.weight_close),
    )
}

/** La courbe, l'avertissement s'il y a lieu, puis les pesées. */
@Composable
private fun Journal(state: WeightUiState.Loaded, onTrendShown: (Boolean) -> Unit, onDelete: (TrendPoint) -> Unit) {
    if (state.empty) {
        NothingWeighedYet()
        return
    }

    WeightChart(state.trend, state.units, trendShown = state.trendShown, onTrendShown = onTrendShown)
    if (state.curveMissing) Note(stringResource(R.string.weight_curve_missing), WeightTestTags.CURVE_MISSING)

    val rows = state.trend.points.asReversed()
    // La plus recente en tete, et gardee en vue quand elle arrive.
    val listState = rememberJournalListState(newest = rows.firstOrNull()?.date)
    LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        items(rows, key = { it.date.toString() }) { Weighing(it, state.units, onDelete) }
    }
}

/**
 * Une pesée : date, poids, tendance du jour. Un appui (ou un appui long) ouvre
 * « Supprimer ». Une nouvelle pesée du même jour remplace l'ancienne.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Weighing(point: TrendPoint, units: UnitSystem, onDelete: (TrendPoint) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    // Dans le systeme de la ligne.
    val description = when (units) {
        UnitSystem.METRIC -> stringResource(
            R.string.weight_row_smoothed_a11y,
            point.date.longLabel(),
            point.weightKg,
            point.trendKg,
        )
        UnitSystem.IMPERIAL -> stringResource(
            R.string.weight_row_smoothed_a11y_pounds,
            point.date.longLabel(),
            kilogramsToPounds(point.weightKg),
            kilogramsToPounds(point.trendKg),
        )
    }

    val menuLabel = stringResource(R.string.weight_row_menu)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(WeightTestTags.weighing(point.date))
            // Avant le noeud d'accessibilite, sinon le clic est efface avec le reste.
            .combinedClickable(
                role = Role.Button,
                onClickLabel = menuLabel,
                onLongClickLabel = menuLabel,
                onLongClick = { menuOpen = true },
                onClick = { menuOpen = true },
            )
            // Un seul noeud par ligne.
            .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                modifier = Modifier.testTag(WeightTestTags.DELETE).menuEntry(),
                text = { Text(stringResource(R.string.weight_row_delete)) },
                onClick = {
                    menuOpen = false
                    onDelete(point)
                },
            )
        }
        Text(
            text = point.date.longLabel(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = weightLabel(point.weightKg, units),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Une pesée dans le système choisi ; la base garde des kilogrammes. */
@Composable
internal fun weightLabel(kilograms: Double, units: UnitSystem): String = when (units) {
    UnitSystem.METRIC -> stringResource(R.string.weight_kg, kilograms)
    UnitSystem.IMPERIAL -> stringResource(R.string.weight_pound, kilogramsToPounds(kilograms))
}

/** Une liste vide dit quoi faire, pas seulement qu'elle est vide. */
@Composable
private fun NothingWeighedYet() {
    Column(modifier = Modifier.testTag(WeightTestTags.EMPTY), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            text = stringResource(R.string.weight_empty_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Note(stringResource(R.string.weight_empty_body))
    }
}

/** Un échec de lecture se dit, pas un journal vide. */
@Composable
private fun Unreadable() {
    Column(
        modifier = Modifier.testTag(WeightTestTags.UNREADABLE),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(
            text = stringResource(R.string.weight_error_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Note(stringResource(R.string.weight_error_body))
    }
}

@Composable
private fun Note(text: String, tag: String? = null) {
    Text(
        text = text,
        modifier = if (tag == null) Modifier else Modifier.testTag(tag),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** « lundi 10 août 2026 », dans la langue de l'appareil. */
private fun LocalDate.longLabel(): String = format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
