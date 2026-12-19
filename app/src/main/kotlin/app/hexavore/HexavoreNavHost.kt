package app.hexavore

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import app.hexavore.core.ui.popKeepingRoot
import app.hexavore.feature.capture.analyseScreen
import app.hexavore.feature.capture.navigateToAnalyse
import app.hexavore.feature.entry.EntryDestination
import app.hexavore.feature.entry.entryScreen
import app.hexavore.feature.entry.keptUnderEntry
import app.hexavore.feature.entry.navigateToEntry
import app.hexavore.feature.entry.navigateToEntryAgain
import app.hexavore.feature.entry.navigateToEntryFor
import app.hexavore.feature.entry.navigateToEntryForFavorite
import app.hexavore.feature.entry.navigateToEntryForProposal
import app.hexavore.feature.entry.navigateToEntryForScan
import app.hexavore.feature.entry.navigateToFavoriteEditor
import app.hexavore.feature.home.EntryRequest
import app.hexavore.feature.home.HomeDestination
import app.hexavore.feature.home.HomeRoutes
import app.hexavore.feature.home.homeScreen
import app.hexavore.feature.onboarding.OnboardingDestination
import app.hexavore.feature.onboarding.onboardingScreen
import app.hexavore.feature.progress.navigateToProgress
import app.hexavore.feature.progress.progressScreen
import app.hexavore.feature.scan.navigateToScan
import app.hexavore.feature.scan.scanScreen
import app.hexavore.feature.search.navigateToFavorites
import app.hexavore.feature.search.navigateToManualEntry
import app.hexavore.feature.search.navigateToManualEntryFor
import app.hexavore.feature.search.navigateToSearch
import app.hexavore.feature.search.navigateToSearchForDraft
import app.hexavore.feature.search.searchScreens
import app.hexavore.feature.settings.navigateToKeyGuide
import app.hexavore.feature.settings.navigateToRestoreAtStart
import app.hexavore.feature.settings.navigateToSettings
import app.hexavore.feature.settings.settingsScreens
import app.hexavore.feature.weight.navigateToWeight
import app.hexavore.feature.weight.weightScreen
import app.hexavore.integration.reminders.ReminderAction
import app.hexavore.integration.reminders.ReminderTap

/**
 * Le graphe de navigation, dans `:app`, le seul module qui connaît tous les autres. Routes
 * typées : un argument oublié ne compile pas.
 */
@Composable
fun HexavoreNavHost(
    modifier: Modifier = Modifier,
    /** Le bouton d'un rappel touché, à suivre une fois ; ignoré avant la fin de l'onboarding. */
    reminderTap: ReminderTap? = null,
    onReminderTapHandled: () -> Unit = {},
    viewModel: StartDestinationViewModel = hiltViewModel(),
) {
    val start by viewModel.destination.collectAsStateWithLifecycle()

    // Rien tant qu'on ne sait pas : pas d'accueil qui saute vers l'onboarding.
    val destination = start ?: return
    val onboarding = destination == StartDestination.ONBOARDING

    HexavoreNavHost(
        startDestination = if (onboarding) OnboardingDestination else HomeDestination,
        modifier = modifier,
        reminderTap = reminderTap.takeUnless { onboarding },
        onReminderTapHandled = onReminderTapHandled,
    )
}

/**
 * Le `NavHost`, construit une fois avec son départ : `startDestination` n'est pas relu
 * ensuite.
 */
@Composable
private fun HexavoreNavHost(
    startDestination: Any,
    modifier: Modifier = Modifier,
    reminderTap: ReminderTap? = null,
    onReminderTapHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val entryRequest = remember { EntryRequest() }

    // Un bouton de rappel part toujours de l'accueil : retour en arriere compris.
    LaunchedEffect(reminderTap) {
        val tap = reminderTap ?: return@LaunchedEffect
        if (tap.action != ReminderAction.OPEN) navController.backToHome()
        when (tap.action) {
            ReminderAction.OPEN -> Unit
            ReminderAction.NOTE -> entryRequest.request()
            ReminderAction.PHOTO -> navController.navigateToAnalyse(shoot = true)
            ReminderAction.AGAIN -> tap.dish?.let(navController::navigateToEntryAgain)
        }
        onReminderTapHandled()
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        // Vers la validation, l'ecran quitte reste peint dessous.
        exitTransition = { keptUnderEntry(otherwise = fadeOut(tween(NAV_FADE_MILLIS))) },
    ) {
        homeScreen(
            entryRequest = entryRequest,
            routes = HomeRoutes(
                // Le bouton ouvre la recherche, qui porte la saisie manuelle.
                onAddDish = { navController.navigateToSearch() },
                onScan = { navController.navigateToScan() },
                // Les modes d'IA, grises sans cle.
                onAnalyse = { navController.navigateToAnalyse() },
                // La meme destination, appareil photo ouvert.
                onShoot = { navController.navigateToAnalyse(shoot = true) },
                // La proposition attend dans le depot ; on n'a pas quitte l'accueil.
                onProposal = { navController.navigateToEntryForProposal() },
                onEditDish = { dishId -> navController.navigateToEntry(dishId) },
                onSetUpGoal = { navController.navigate(OnboardingDestination) },
                onOpenSettings = { navController.navigateToSettings() },
                // Le guide de la cle, pose sur les reglages d'IA.
                onConfigureAi = { navController.navigateToKeyGuide() },
                onOpenFavorites = { navController.navigateToFavorites() },
                onOpenWeight = { navController.navigateToWeight() },
                onOpenProgress = { navController.navigateToProgress() },
            ),
        )
        onboardingScreen(
            onDone = navController::replaceWithHome,
            onRestore = { navController.navigateToRestoreAtStart() },
        )
        settingsScreens(
            navController,
            // Corriger un favori ouvre l'ecran de saisie sur lui.
            onEditFavorite = navController::navigateToFavoriteEditor,
            // Le journal est revenu : l'onboarding n'a plus rien a demander.
            onRestoredAtStart = navController::replaceWithHome,
        )
        weightScreen(onClose = { navController.popKeepingRoot() })
        progressScreen(onClose = { navController.popKeepingRoot() })
        captureScreens(navController)
    }
}

/**
 * Les modes de saisie et la validation où ils se rejoignent. Ils s'effacent derrière elle :
 * un retour rend l'accueil.
 */
private fun NavGraphBuilder.captureScreens(navController: NavHostController) {
    entryScreen(
        onAddFood = { navController.navigateToSearchForDraft() },
        onClose = { navController.popKeepingRoot() },
    )
    analyseScreen(
        // Ce que le modele a propose attend dans le depot (`OpenDraft`).
        onProposal = {
            navController.popBackStack(HomeDestination, inclusive = false)
            navController.navigateToEntryForProposal()
        },
        // La saisie manuelle, si le fournisseur est en panne.
        onManual = {
            navController.popBackStack(HomeDestination, inclusive = false)
            navController.navigateToSearch()
        },
        onClose = { navController.popKeepingRoot() },
    )
    scanScreen(
        // La modale s'efface derriere la validation.
        onProduct = { foodId ->
            navController.popBackStack(HomeDestination, inclusive = false)
            navController.navigateToEntryForScan(foodId)
        },
        // Le code lu voyage : l'aliment cree sera reconnu au prochain scan.
        onCreateFood = { barcode ->
            navController.popBackStack(HomeDestination, inclusive = false)
            navController.navigateToManualEntryFor(barcode)
        },
        onSearchByName = {
            navController.popBackStack(HomeDestination, inclusive = false)
            navController.navigateToSearch()
        },
        onClose = { navController.popKeepingRoot() },
    )
    searchScreens(navController)
}

/** La recherche, les favoris et l'aliment personnel, qui s'effacent derrière la validation. */
private fun NavGraphBuilder.searchScreens(navController: NavHostController) {
    searchScreens(
        onPick = { foodId, addToDraft ->
            if (addToDraft) {
                // Le choix revient a l'ecran qui l'a demande.
                navController.previousBackStackEntry
                    ?.savedStateHandle
                    ?.set(EntryDestination.PICKED_FOOD, foodId.value)
                navController.popKeepingRoot()
            } else {
                // La recherche s'efface derriere la validation.
                navController.popBackStack(HomeDestination, inclusive = false)
                navController.navigateToEntryFor(foodId)
            }
        },
        onManualEntry = { name, addToDraft -> navController.navigateToManualEntry(name, addToDraft) },
        // Un favori ouvre la validation preremplie.
        onPickFavorite = { favoriteId ->
            navController.popBackStack(HomeDestination, inclusive = false)
            navController.navigateToEntryForFavorite(favoriteId)
        },
        // Modifier le favori lui-meme : enregistrer y reecrit le modele.
        onEditFavorite = { favoriteId ->
            navController.popBackStack(HomeDestination, inclusive = false)
            navController.navigateToFavoriteEditor(favoriteId)
        },
        onClose = { navController.popKeepingRoot() },
    )
}

/** La duree du fondu que `NavHost` applique d'office : la reprendre, c'est ne rien changer ailleurs. */
private const val NAV_FADE_MILLIS = 700

/** L'accueil, seul dans la pile : `popUpTo(0)` vide la pile, même si l'onboarding était le départ. */
private fun NavHostController.replaceWithHome() {
    navigate(HomeDestination) {
        popUpTo(0) { inclusive = true }
        launchSingleTop = true
    }
}

/**
 * L'accueil sous la pile, sans le recréer : une demande de saisie posée juste après est lue
 * par l'accueil qui reste à l'écran. Recréé, il perdrait la demande avec son menu.
 */
private fun NavHostController.backToHome() {
    navigate(HomeDestination) {
        popUpTo<HomeDestination>()
        launchSingleTop = true
    }
}
