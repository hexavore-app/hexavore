package app.hexavore.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.AdjustmentCard
import app.hexavore.domain.goal.AdjustmentSuggestion
import app.hexavore.domain.notice.Notice
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.progress.Achievement
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Progress
import app.hexavore.domain.usecase.AdjustmentResponse
import java.time.LocalDate
import java.time.YearMonth

/** La barre du bas : ce qu'elle montre et ce qu'elle déclenche. */
@Immutable
data class QuickEntry(
    val state: QuickEntryUiState = QuickEntryUiState(),
    val onSend: (String) -> Unit = {},
    val onCancel: () -> Unit = {},
    val onDismissError: () -> Unit = {},
    /** Ouvrir la barre, une fois, à la demande d'un rappel. */
    val request: EntryRequest = EntryRequest(),
)

/** La progression pour l'accueil : le bandeau et la célébration, du même modèle. */
@Immutable
data class ProgressPanel(
    val progress: Progress = Progress.NONE,
    /** Ce qui pousse avec elle, choisi dans l'apparence. */
    val growthKind: GrowthKind = GrowthKind.PLANT,
    /** Ce qui vient de tomber, un à la fois, ou `null`. */
    val celebrating: Achievement? = null,
    val onCelebrated: () -> Unit = {},
    /** Des points à faire avancer sur l'anneau, avec le halo ; la célébration attend. */
    val gain: PointsGain? = null,
    val onGainShown: (upTo: Long) -> Unit = {},
    val onOpen: () -> Unit = {},
)

/** La barre du bas, branchée sur son modèle. */
@Composable
internal fun quickEntryPanel(onProposal: () -> Unit, request: EntryRequest = EntryRequest()): QuickEntry {
    val viewModel: QuickEntryViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ProposalHandoff(proposed = state.proposed, onNavigated = viewModel::onNavigated, onProposal = onProposal)

    return QuickEntry(
        state = state,
        onSend = viewModel::onSend,
        onCancel = viewModel::onCancel,
        onDismissError = viewModel::onDismissError,
        request = request,
    )
}

/**
 * La progression, branchée sur son modèle. Elle avance ici, sur l'écran qu'on ouvre : la
 * célébration suit le geste.
 */
@Composable
internal fun progressPanel(onOpen: () -> Unit): ProgressPanel {
    val viewModel: HomeProgressViewModel = hiltViewModel()
    val progress by viewModel.uiState.collectAsStateWithLifecycle()
    val celebrating by viewModel.celebrating.collectAsStateWithLifecycle()
    val growthKind by viewModel.growthKind.collectAsStateWithLifecycle()
    val gain by viewModel.gain.collectAsStateWithLifecycle()

    return ProgressPanel(
        progress = progress,
        growthKind = growthKind,
        celebrating = celebrating.firstOrNull(),
        onCelebrated = viewModel::onCelebrated,
        gain = gain,
        onGainShown = viewModel::onGainShown,
        onOpen = onOpen,
    )
}

/**
 * Ce que le calendrier marque : la veille vide, les jours sauvés par un joker, et ceux que
 * le message d'ouverture vient d'annoncer, à givrer.
 */
@Composable
internal fun calendarMarks(notices: Set<Notice>, progress: ProgressPanel): CalendarMarks {
    val opening: OpeningMessageViewModel = hiltViewModel()
    val frosting by opening.frosting.collectAsStateWithLifecycle()
    return CalendarMarks(
        flagYesterday = Notice.YESTERDAY_EMPTY in notices,
        frozen = progress.progress.streaks.saved,
        frosting = frosting,
        onFrosted = opening::onFrosted,
    )
}

/** L'accueil cède la place à la validation, une fois ; `onNavigated` referme le drapeau. */
@Composable
private fun ProposalHandoff(proposed: Boolean, onNavigated: () -> Unit, onProposal: () -> Unit) {
    LaunchedEffect(proposed) {
        if (!proposed) return@LaunchedEffect
        onNavigated()
        onProposal()
    }
}

/** La correction que l'adaptation propose, et ses trois réponses. */
@Composable
internal fun SuggestionCard(
    suggestion: AdjustmentSuggestion,
    units: UnitSystem,
    onAdjustment: (AdjustmentResponse) -> Unit,
) {
    AdjustmentCard(
        suggestion = suggestion,
        units = units,
        onAccept = { onAdjustment(AdjustmentResponse.ACCEPT) },
        onIgnore = { onAdjustment(AdjustmentResponse.IGNORE) },
        onStop = { onAdjustment(AdjustmentResponse.STOP) },
    )
}

/** Le calendrier sous le titre. */
internal fun calendarSlot(
    state: CalendarUiState,
    day: LocalDate?,
    marks: CalendarMarks,
    onSelectDay: (LocalDate) -> Unit,
    onVisibleMonth: (YearMonth) -> Unit,
): @Composable (Boolean, (Boolean) -> Unit) -> Unit = { expanded, onExpandedChange ->
    CalendarPane(
        state = state,
        // Toucher une pastille change la date de l'ecran, sans naviguer.
        onOpenDay = onSelectDay,
        onVisibleMonth = onVisibleMonth,
        selected = day,
        // La pastille de la veille et le givre se posent sur leur jour.
        marks = marks,
        expanded = expanded,
        onExpandedChange = onExpandedChange,
    )
}
