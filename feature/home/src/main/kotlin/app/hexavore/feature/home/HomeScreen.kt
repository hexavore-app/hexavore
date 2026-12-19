package app.hexavore.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.LevelCelebration
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.core.designsystem.theme.Timing
import app.hexavore.domain.appearance.DishDisplayStyle
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.goal.AdjustmentSuggestion
import app.hexavore.domain.notice.Notice
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.progress.Achievement
import app.hexavore.domain.usecase.AdjustmentResponse
import app.hexavore.feature.home.tour.GuidedTour
import app.hexavore.feature.home.tour.TourAnchors
import app.hexavore.feature.home.tour.TourStep
import app.hexavore.feature.home.tour.TourTarget
import app.hexavore.feature.home.tour.TourViewModel
import app.hexavore.feature.home.tour.hidesKeyWarning
import app.hexavore.feature.home.tour.tourAnchorOrNot
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

/** L'accueil, branché sur le graphe d'injection. */
@Composable
fun HomeRoute(routes: HomeRoutes, entryRequest: EntryRequest = EntryRequest()) {
    // La question des notifications, une fois, pour qui n'a pas vu l'onboarding la poser.
    FirstRunNotificationRequest()
    // Une seule fois, apres un plantage.
    CrashReportOffer()
    // Une astuce ou la demande d'avis, jamais a cote du rapport de plantage ni pendant le
    // tour.
    OpeningMessageHost(onConfigureAi = routes.onConfigureAi)

    val viewModel: HomeViewModel = hiltViewModel()
    val calendarViewModel: CalendarViewModel = hiltViewModel()
    val calendar by calendarViewModel.uiState.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingUndo by viewModel.pendingUndo.collectAsStateWithLifecycle()
    val nameTaken by viewModel.favoriteNameTaken.collectAsStateWithLifecycle()
    val aiConfigured by viewModel.aiConfigured.collectAsStateWithLifecycle()
    val suggestion by viewModel.suggestion.collectAsStateWithLifecycle()
    val day by viewModel.selectedDay.collectAsStateWithLifecycle()
    val dishStyle by viewModel.dishStyle.collectAsStateWithLifecycle()
    val copiedTo by viewModel.copiedTo.collectAsStateWithLifecycle()
    // La cle acceptee : on revient ici depuis l'ecran des cles.
    val acceptance: KeyAcceptanceViewModel = hiltViewModel()
    val accepted by acceptance.accepted.collectAsStateWithLifecycle()
    val noticeViewModel: NoticeViewModel = hiltViewModel()
    val notices by noticeViewModel.notices.collectAsStateWithLifecycle()
    // Le plat neuf : on revient ici depuis la validation.
    val newDishViewModel: NewDishViewModel = hiltViewModel()
    val newDish by newDishViewModel.newDish.collectAsStateWithLifecycle()
    val progress = progressPanel(routes.onOpenProgress)
    val marks = calendarMarks(notices, progress)

    // Le tour guidé du premier lancement, posé sur cet écran ; les éléments déposent leur
    // position dans [anchors].
    val tourViewModel: TourViewModel = hiltViewModel()
    val tourStep by tourViewModel.step.collectAsStateWithLifecycle()
    val anchors = remember { TourAnchors() }

    HomeScreen(
        state = state,
        drawn = rememberHexagonDrawn(state),
        pendingUndo = pendingUndo,
        // `null` : apparence neutre, pendant que le tour presente la barre.
        aiConfigured = aiConfigured.takeUnless { tourStep.hidesKeyWarning() },
        favoriteNameTaken = nameTaken,
        onDismissFavoriteError = viewModel::onDismissFavoriteError,
        suggestion = suggestion,
        suggestionUnits = viewModel.units.collectAsStateWithLifecycle().value,
        onAdjustment = viewModel::onAdjustment,
        dishStyle = dishStyle,
        day = day,
        today = calendar.today,
        onBackToToday = { viewModel.onSelectDay(null) },
        onSelectDay = viewModel::onSelectDay,
        notices = notices,
        entry = quickEntryPanel(routes.onProposal, entryRequest),
        progress = progress,
        calendar = calendarSlot(calendar, day, marks, viewModel::onSelectDay, calendarViewModel::onVisibleMonth),
        // Construites la ou elles sont decrites.
        actions = remember(viewModel, routes) { routes.toActions(viewModel) },
        anchors = anchors,
        tour = tourOverlay(tourStep, anchors, aiConfigured != true, tourViewModel, routes.onConfigureAi),
        news = HomeNews(
            copiedTo = copiedTo,
            onCopyShown = viewModel::onCopyShown,
            keyAccepted = accepted,
            onKeyAcceptedShown = acceptance::onShown,
            newDish = newDish,
            onNewDishShown = newDishViewModel::onShown,
        ),
    )
}

/** Le tour guidé à jouer, ou `null`. « Configurer » le termine avant de naviguer. */
private fun tourOverlay(
    step: TourStep?,
    anchors: TourAnchors,
    keyless: Boolean,
    viewModel: TourViewModel,
    onConfigureAi: () -> Unit,
): (@Composable (ScrollState) -> Unit)? = step?.let {
    { scroll ->
        GuidedTour(
            step = it,
            anchors = anchors,
            scroll = scroll,
            keyless = keyless,
            onNext = { viewModel.onNext(keyless) },
            onConfigureAi = {
                // Une reponse : le tour ne revient pas.
                viewModel.onConfigure()
                onConfigureAi()
            },
            onFinish = viewModel::onFinish,
        )
    }
}

/** L'accueil, sans état : le bloc de la journée, puis les plats. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    /** Voir [rememberHexagonDrawn]. */
    drawn: Boolean,
    pendingUndo: Dish?,
    actions: HomeActions,
    modifier: Modifier = Modifier,
    aiConfigured: Boolean? = null,
    /** Ou tombent les elements dont le tour guide parle. Inutilise sans tour. */
    anchors: TourAnchors? = null,
    /**
     * Le tour guide, qui recoit le defilement de la page pour amener l'element sous les
     * yeux.
     */
    tour: (@Composable (ScrollState) -> Unit)? = null,
    favoriteNameTaken: Boolean = false,
    onDismissFavoriteError: () -> Unit = {},
    /** La correction proposée, en tête, sous le calendrier, ou `null`. */
    suggestion: AdjustmentSuggestion? = null,
    /** Le système dans lequel cette carte dit ses rythmes. */
    suggestionUnits: UnitSystem = UnitSystem.METRIC,
    onAdjustment: (AdjustmentResponse) -> Unit = {},
    /** Le style des plats. Simplifié par défaut. */
    dishStyle: DishDisplayStyle = DishDisplayStyle.SIMPLE,
    /** Le jour affiche, ou `null` pour aujourd'hui. */
    day: LocalDate? = null,
    /** Aujourd'hui, venu du calendrier : une seule source. Il borne le glissement. */
    today: LocalDate,
    onBackToToday: () -> Unit = {},
    /** Change le jour affiché. Le port range « aujourd'hui » comme `null` lui-même. */
    onSelectDay: (LocalDate) -> Unit = {},
    /** Ce qui merite une pastille. Vide dans les apercus, qui n'ont rien a signaler. */
    notices: Set<Notice> = emptySet(),
    /** Ce que la barre du bas a en cours, produit par [QuickEntryViewModel]. */
    entry: QuickEntry = QuickEntry(),
    /** La progression et ce qui attend d'être fêté. Vide par défaut. */
    progress: ProgressPanel = ProgressPanel(),
    /**
     * L'en-tete escamotable, ou rien. Il recoit son etat de repli : c'est l'ecran qui
     * recoit le defilement.
     */
    calendar: @Composable (expanded: Boolean, onExpandedChange: (Boolean) -> Unit) -> Unit = { _, _ -> },
    /** Ce qu'il y a à annoncer : une copie partie ailleurs, une clé acceptée. */
    news: HomeNews = HomeNews(),
) {
    var calendarExpanded by rememberSaveable { mutableStateOf(false) }

    // Le retour du systeme ramene a aujourd'hui.
    BackHandler(enabled = day != null) { onBackToToday() }

    // Le defilement de la page : lu par la connexion, utilise par la colonne.
    val dayScroll = rememberScrollState()
    val collapseOnScroll = rememberCalendarScroll(calendarExpanded, dayScroll) { calendarExpanded = it }

    // Le quartier regarde de pres, repose a chaque changement de jour.
    val focus = rememberDayFocus(day, dayScroll)

    // Partage par le titre et la journee, separes par le calendrier.
    val swipe = rememberDaySwipe()
    val snackbarHostState = rememberUndoBar(pendingUndo, actions.onUndo, actions.onUndoExpired)
    AnnonceLesNouvelles(news, snackbarHostState)
    val (halo, ring) = rememberArrival(news, progress, dayScroll)
    val figure = remember(focus, halo, drawn) { DayFigure(focus, halo, drawn) }

    // Le Scaffold, puis ce qui le recouvre : le voile du tour doit couvrir aussi la barre
    // du bas.
    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            // Aucune marge de clavier : le `Scaffold` leve deja la barre du bas, et une
            // marge en plus la montait de trop.
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            // Une barre du bas reservee par le `Scaffold` : la page s'arrete au-dessus.
            bottomBar = {
                QuickEntryBar(actions = actions, aiConfigured = aiConfigured, entry = entry, anchors = anchors)
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = Spacing.screenMargin)
                    .closingTaps(focus),
                verticalArrangement = Arrangement.spacedBy(Spacing.xl),
            ) {
                // Titre et calendrier fixes : le mois deplie defile pour son compte.
                DayHeader(actions, day, today, swipe, onBackToToday, notices, progress, ring, anchors)
                Box(modifier = Modifier.tourAnchorOrNot(anchors, TourTarget.CALENDAR)) {
                    calendar(calendarExpanded) { calendarExpanded = it }
                }

                // Le glissement porte sur ce qui defile, jamais sur le calendrier.
                SwipingDay(
                    state = swipe,
                    shown = day ?: today,
                    today = today,
                    earliest = today.minusMonths(MONTHS_BACK),
                    onDay = onSelectDay,
                    modifier = Modifier.weight(1f),
                ) {
                    DayScroll(collapseOnScroll, dayScroll) {
                        // Aujourd'hui seulement.
                        suggestion?.takeIf { day == null }?.let { SuggestionCard(it, suggestionUnits, onAdjustment) }
                        LoadedDay(
                            state = state,
                            dishStyle = dishStyle,
                            actions = actions,
                            figure = figure,
                            favoriteNameTaken = favoriteNameTaken,
                            onDismissFavoriteError = onDismissFavoriteError,
                            today = today,
                            anchors = anchors,
                        )
                    }
                }
            }
        }

        Overlays(tour, dayScroll, progress, ring, entry, newsPending = news.newDish != null || halo.settling)
    }
}

/**
 * Ce qui se pose sur l'accueil : le voile de l'analyse, le tour, puis la célébration. Celle-ci attend que
 * l'accueil soit sorti de son fondu, que le halo et l'anneau aient joué ; partie, elle va
 * à son terme même si un gain arrive derrière.
 */
@Composable
private fun Overlays(
    tour: (@Composable (ScrollState) -> Unit)?,
    scroll: ScrollState,
    progress: ProgressPanel,
    ring: RingMotion,
    entry: QuickEntry,
    newsPending: Boolean,
) {
    // Le voile passe avant le tour : une analyse en cours reste visible sous lui.
    QuickAnalysisVeil(state = entry.state, onCancel = entry.onCancel)
    if (tour != null) {
        tour(scroll)
        return
    }

    val state by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val clear = state.isAtLeast(Lifecycle.State.RESUMED) && !newsPending && progress.gain == null

    // Par-dessus tout, aux marges du systeme.
    progress.celebrating?.let { achievement ->
        // Une composition par evenement : avec le titre pour cle, le second palier heritait
        // d'un minuteur ecoule et la file se bloquait.
        key(achievement) {
            var started by remember { mutableStateOf(false) }
            LaunchedEffect(clear) { if (clear) started = true }
            if (started && achievement is Achievement.LevelReached) {
                LevelCelebration(
                    reached = achievement,
                    kind = progress.growthKind,
                    vitality = progress.progress.vitality,
                    onDone = progress.onCelebrated,
                    origin = ring.center,
                )
            }
        }
    }
}

/**
 * Les trois états d'une lecture : chargement, journée, échec (dit, jamais montré comme une
 * journée vide).
 */
@Composable
private fun LoadedDay(
    state: HomeUiState,
    dishStyle: DishDisplayStyle,
    actions: HomeActions,
    figure: DayFigure,
    favoriteNameTaken: Boolean,
    onDismissFavoriteError: () -> Unit,
    today: LocalDate,
    anchors: TourAnchors? = null,
) {
    when (state) {
        HomeUiState.Loading -> Unit
        is HomeUiState.Content -> DayContent(
            content = state,
            style = dishStyle,
            actions = actions,
            figure = figure,
            favoriteNameTaken = favoriteNameTaken,
            onDismissFavoriteError = onDismissFavoriteError,
            today = today,
            anchors = anchors,
        )

        HomeUiState.Error -> UnreadableDay(actions.onRetry)
    }
}

/**
 * Un appui à côté referme la bulle des sources : il n'arrive ici que si aucun enfant ne l'a
 * consommé. Rien quand la bulle est fermée.
 */
private fun Modifier.closingTaps(focus: MacroFocus): Modifier =
    if (focus.macro == null) this else pointerInput(focus) { detectTapGestures { focus.clear() } }

/**
 * La barre qui rattrape un plat supprimé, cinq secondes (affichage indéfini et délai :
 * `SnackbarDuration` n'offre que quatre ou dix). Voir `Timing` dans `:core:designsystem`.
 */
@Composable
private fun rememberUndoBar(pendingUndo: Dish?, onUndo: () -> Unit, onExpired: () -> Unit): SnackbarHostState {
    val host = remember { SnackbarHostState() }
    val deleted = stringResource(R.string.home_dish_deleted)
    val undo = stringResource(R.string.home_dish_undo)

    LaunchedEffect(pendingUndo) {
        if (pendingUndo == null) return@LaunchedEffect
        val result = withTimeoutOrNull(Timing.UNDO_WINDOW_MILLIS) {
            host.showSnackbar(message = deleted, actionLabel = undo, duration = SnackbarDuration.Indefinite)
        }
        if (result == SnackbarResult.ActionPerformed) onUndo() else onExpired()
    }

    return host
}

/**
 * Branche le défilement de la page sur le calendrier ; les règles sont dans
 * `collapsingDelta` et `pulledBy`.
 */
@Composable
private fun rememberCalendarScroll(
    expanded: Boolean,
    scroll: ScrollState,
    onExpandedChange: (Boolean) -> Unit,
): NestedScrollConnection {
    // Lues a chaque geste : la connexion survit aux recompositions.
    val deplie by rememberUpdatedState(expanded)
    val change by rememberUpdatedState(onExpandedChange)
    val pullToExpand = with(LocalDensity.current) { ExpandPull.toPx() }

    // La traction vers le bas, en haut de page, accumulee.
    var pulled by remember { mutableFloatStateOf(0f) }

    return remember(pullToExpand, scroll) {
        object : NestedScrollConnection {
            // Tout se decide avant l'enfant : l'etirement d'Android consomme le reste.
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val replie = collapsingDelta(deplie, available)
                if (replie != Offset.Zero) {
                    change(false)
                    return replie
                }

                pulled = pulledBy(
                    previous = pulled,
                    expanded = deplie,
                    atTop = scroll.value == 0,
                    available = available,
                    byUser = source == NestedScrollSource.UserInput,
                )
                if (pulled >= pullToExpand) {
                    change(true)
                    pulled = 0f
                }
                // Rien n'est repris.
                return Offset.Zero
            }
        }
    }
}

/**
 * Ce qui défile sous le calendrier. La connexion de repli est posée ici et non sur la
 * page : englobant le calendrier, elle refermait le mois qu'on voulait faire défiler.
 */
@Composable
private fun DayScroll(
    collapseOnScroll: NestedScrollConnection,
    scroll: ScrollState,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            // Toute la place que le glissement lui donne.
            .fillMaxSize()
            .nestedScroll(collapseOnScroll)
            .verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        content()
        // Un peu d'air au-dessus de la barre du bas.
        Spacer(modifier = Modifier.height(Spacing.sm))
    }
}

/** La journée, avec ou sans objectif. Sans objectif, les six totaux s'affichent sans jauge. */
@Composable
internal fun DayContent(
    content: HomeUiState.Content,
    style: DishDisplayStyle,
    actions: HomeActions,
    figure: DayFigure,
    favoriteNameTaken: Boolean,
    onDismissFavoriteError: () -> Unit,
    today: LocalDate,
    anchors: TourAnchors? = null,
) {
    val summary = content.summary
    val goal = summary.goal
    if (goal != null) {
        // L'ancre du tour tient le bloc de la journee.
        Box(modifier = Modifier.tourAnchorOrNot(anchors, TourTarget.DAY)) {
            MacroBlock(summary, goal, figure.focus, figure.halo, figure.drawn, anchors)
        }
    } else {
        // Sans objectif : une invitation ; avant le premier objectif : une explication.
        if (summary.beforeFirstGoal) BeforeFirstGoal() else NoGoal(actions.onSetUpGoal)
        MacroTotalsOnly(summary)
    }
    if (summary.logged) {
        DishList(
            content = content,
            style = style,
            actions = actions,
            favoriteNameTaken = favoriteNameTaken,
            onDismissFavoriteError = onDismissFavoriteError,
            today = today,
            halo = figure.halo,
        )
    } else {
        EmptyDay(past = summary.date.isBefore(today))
    }
}
