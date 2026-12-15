package app.hexavore.feature.onboarding

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.MacroHexagon
import app.hexavore.core.designsystem.component.NeonButton
import app.hexavore.core.designsystem.component.NeonButtonAvailability
import app.hexavore.core.designsystem.component.NeonButtonStyle
import app.hexavore.core.designsystem.component.NotificationRationaleDialog
import app.hexavore.core.designsystem.component.heightProblem
import app.hexavore.core.designsystem.component.targetProblem
import app.hexavore.core.designsystem.component.weightProblem
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.profile.BodyBounds
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.usecase.GoalPlan
import kotlin.math.roundToInt

/** Les cinq étapes, branchées sur le graphe d'injection. */
@Composable
internal fun OnboardingRoute(
    onDone: () -> Unit,
    onRestore: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val finish = { viewModel.onFinish(onDone) }
    val askNotifications = rememberNotificationRequest(onSettled = finish)
    val context = LocalContext.current
    var explaining by rememberSaveable { mutableStateOf(false) }
    val onFinish = remember(context) {
        { if (context.mustAskNotifications()) explaining = true else finish() }
    }

    if (explaining) {
        NotificationRationaleDialog(
            onAccept = {
                explaining = false
                askNotifications()
            },
            onDecline = {
                explaining = false
                finish()
            },
            onDismiss = { explaining = false },
        )
    }

    OnboardingScreen(
        state = state,
        actions = remember(viewModel, onFinish, onRestore) {
            OnboardingActions(
                onAnswers = viewModel::onAnswers,
                onUseReachableDate = viewModel::onUseReachableDate,
                onNext = viewModel::onNext,
                onBack = viewModel::onBack,
                onFinish = onFinish,
                onRestore = onRestore,
            )
        },
    )
}

/**
 * Vrai s'il reste une permission de notifier à demander : Android 13 et plus, pas encore
 * accordée. Accordée d'avance, l'explication n'aurait rien à annoncer.
 */
private fun Context.mustAskNotifications(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
    PackageManager.PERMISSION_GRANTED

/**
 * La permission de notifier, demandée au dernier geste, après l'explication.
 * Accordée ou refusée, `onSettled` mène à l'accueil. Sous Android 13, rien à demander.
 */
@Composable
private fun rememberNotificationRequest(onSettled: () -> Unit): () -> Unit {
    val settled = rememberUpdatedState(onSettled)
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        settled.value()
    }

    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            request.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            settled.value()
        }
    }
}

/**
 * Une question par écran. Tant qu'il manque une réponse, une ligne sous « Continuer » dit
 * laquelle ; l'appui referme le clavier pour la montrer (le champ fautif passe en rouge).
 * Le retour du système recule d'une étape ; à la première, il rend la main au système.
 */
@Composable
internal fun OnboardingScreen(state: OnboardingUiState, actions: OnboardingActions) {
    val focus = LocalFocusManager.current
    val blocked = state.blocker?.let { blockerMessage(it, state.answers, state.units) }

    BackHandler(enabled = state.step != OnboardingStep.WELCOME, onBack = actions.onBack)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            LinearProgressIndicator(
                progress = { (state.step.index + 1f) / OnboardingStep.COUNT },
                modifier = Modifier.fillMaxWidth(),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                when (state.step) {
                    OnboardingStep.WELCOME -> WelcomeStep(state.answers, actions.onAnswers, actions.onRestore)
                    OnboardingStep.ABOUT_YOU -> AboutYouStep(state.answers, state.today, state.units, actions.onAnswers)
                    OnboardingStep.ACTIVITY -> ActivityStep(state.answers, actions.onAnswers)
                    OnboardingStep.OBJECTIVE ->
                        ObjectiveStep(state.answers, state.today, state.units, state.plan, actions.onAnswers)

                    OnboardingStep.RESULT -> ResultStep(state.plan, state.answers.strategy, state.units, actions)
                }
                if (state.failed) Body(stringResource(R.string.onboarding_save_failed), OnboardingTestTags.SAVE_FAILED)
            }

            Navigation(
                state = state,
                actions = actions,
                blocked = blocked,
                // Le clavier replie, la ligne qui dit ce qui manque se voit.
                onBlocked = { focus.clearFocus() },
            )
        }
    }
}

/**
 * Un seul bouton lumineux, celui qui avance. Indisponible, il garde sa forme, et une ligne
 * dessous dit ce qui manque : grisé seul, il passait pour une panne. « Retour » n'est qu'un
 * texte : à égalité, il volait le regard au bouton qui compte.
 */
@Composable
private fun Navigation(state: OnboardingUiState, actions: OnboardingActions, blocked: String?, onBlocked: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        if (state.step == OnboardingStep.RESULT) {
            NeonButton(
                text = stringResource(R.string.onboarding_start),
                onClick = actions.onFinish,
                modifier = Modifier.fillMaxWidth().testTag(OnboardingTestTags.FINISH),
                style = NeonButtonStyle.FILLED,
                availability = if (state.saving) {
                    NeonButtonAvailability.DISABLED
                } else {
                    NeonButtonAvailability.AVAILABLE
                },
            )
        } else {
            NeonButton(
                text = stringResource(R.string.onboarding_next),
                // Le bouton indisponible repond par l'explication.
                onClick = { if (state.canContinue) actions.onNext() else onBlocked() },
                modifier = Modifier.fillMaxWidth().testTag(OnboardingTestTags.NEXT),
                style = NeonButtonStyle.FILLED,
                availability = if (state.canContinue) {
                    NeonButtonAvailability.AVAILABLE
                } else {
                    NeonButtonAvailability.UNAVAILABLE
                },
            )
            if (!state.canContinue && blocked != null) {
                Text(
                    text = blocked,
                    // Annoncee a chaque changement : c'est la reponse au bouton.
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .testTag(OnboardingTestTags.MISSING),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (state.step != OnboardingStep.WELCOME) {
            TextButton(
                onClick = actions.onBack,
                modifier = Modifier.fillMaxWidth().testTag(OnboardingTestTags.BACK),
            ) { Text(stringResource(R.string.onboarding_back)) }
        }
    }
}

/**
 * **5. Tes objectifs.** Les six chiffres expliqués. Si un garde-fou a mordu, la date
 * atteignable est proposée plutôt qu'un refus.
 */
@Composable
private fun ResultStep(plan: GoalPlan?, strategy: GoalStrategy?, units: UnitSystem, actions: OnboardingActions) {
    if (plan == null) {
        Body(stringResource(R.string.onboarding_result_unavailable), OnboardingTestTags.RESULT_UNAVAILABLE)
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        StepTitle(stringResource(R.string.onboarding_result_title))

        plan.reachableOn?.let { date ->
            Body(stringResource(R.string.onboarding_capped, date.formatLong()))
            NeonButton(
                text = stringResource(R.string.onboarding_use_reachable_date),
                onClick = actions.onUseReachableDate,
                style = NeonButtonStyle.OUTLINED,
                modifier = Modifier.testTag(OnboardingTestTags.USE_REACHABLE),
            )
        }
        // Le plancher a retenu tout le deficit : pas de date a proposer, et l'ecran le dit.
        if (plan.withholdingFloorKcal != null) Pace(plan, units)
        if (plan.carbsBelowMinimum) Body(stringResource(R.string.onboarding_carbs_low))

        val reveal = rememberGoalReveal()
        MacroHexagon(
            quarters = reveal.quarters,
            modifier = Modifier
                .fillMaxWidth(HEXAGON_WIDTH)
                .align(Alignment.CenterHorizontally)
                .testTag(OnboardingTestTags.RESULT_HEXAGON),
        )
        GoalLines(plan.goal, strategy, reveal)
    }
}

/** Les six objectifs, qui comptent jusqu'à leur valeur pendant que l'hexagone se dessine. */
@Composable
private fun GoalLines(goal: DailyGoal, strategy: GoalStrategy?, reveal: GoalReveal) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Macro.entries.forEach { macro ->
            Text(
                text = stringResource(macro.lineRes, (goal[macro] * reveal.counted).roundToInt()),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Body(stringResource(macro.explanationRes(strategy)))
        }
    }
}

/** La phrase de la barre. Une valeur invraisemblable reprend celle de son champ. */
@Composable
private fun blockerMessage(blocker: OnboardingBlocker, answers: OnboardingAnswers, units: UnitSystem): String =
    when (blocker) {
        OnboardingBlocker.DISCLAIMER -> stringResource(R.string.onboarding_blocked_disclaimer)
        OnboardingBlocker.IDENTITY -> stringResource(R.string.onboarding_blocked_identity)
        OnboardingBlocker.AGE ->
            stringResource(R.string.onboarding_blocked_age, BodyBounds.AGES.first, BodyBounds.AGES.last)
        OnboardingBlocker.HEIGHT -> heightProblem(answers.heightCm, units)?.text.orEmpty()
        OnboardingBlocker.WEIGHT ->
            weightProblem(answers.currentWeightKg, answers.heightCm, units)?.text.orEmpty()
        OnboardingBlocker.ACTIVITY -> stringResource(R.string.onboarding_blocked_activity)
        OnboardingBlocker.OBJECTIVE -> stringResource(R.string.onboarding_blocked_objective)
        OnboardingBlocker.TARGET -> targetProblem(answers.targetProblem, units)?.text.orEmpty()
        OnboardingBlocker.PACE -> stringResource(R.string.onboarding_blocked_pace)
    }

private val Macro.lineRes: Int
    get() = when (this) {
        Macro.CALORIES -> R.string.onboarding_goal_calories
        Macro.PROTEIN -> R.string.onboarding_goal_protein
        Macro.FIBER -> R.string.onboarding_goal_fiber
        Macro.CARBS -> R.string.onboarding_goal_carbs
        Macro.SUGARS -> R.string.onboarding_goal_sugars
        Macro.FAT -> R.string.onboarding_goal_fat
    }

/**
 * La phrase qui explique un compteur selon l'objectif : un maintien n'a ni échéance ni
 * poids cible.
 */
private fun Macro.explanationRes(strategy: GoalStrategy?): Int {
    val maintaining = strategy == GoalStrategy.MAINTAIN
    return when (this) {
        Macro.CALORIES ->
            if (maintaining) R.string.onboarding_why_calories_maintain else R.string.onboarding_why_calories
        Macro.PROTEIN ->
            if (maintaining) R.string.onboarding_why_protein_maintain else R.string.onboarding_why_protein
        Macro.FIBER -> R.string.onboarding_why_fiber
        Macro.CARBS -> R.string.onboarding_why_carbs
        Macro.SUGARS -> R.string.onboarding_why_sugars
        Macro.FAT -> R.string.onboarding_why_fat
    }
}

/** L'hexagone des objectifs, moins large que l'écran : la liste reste en vue. */
private const val HEXAGON_WIDTH = 0.6f
