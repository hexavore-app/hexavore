package app.hexavore.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.core.ui.FormMemory
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.GoalId
import app.hexavore.domain.goal.GoalOrigin
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.goal.Goals
import app.hexavore.domain.identity.IdGenerator
import app.hexavore.domain.profile.Activity
import app.hexavore.domain.profile.Profiles
import app.hexavore.domain.profile.Sex
import app.hexavore.domain.profile.UserProfile
import app.hexavore.domain.profile.WeightEntry
import app.hexavore.domain.profile.WeightLog
import app.hexavore.domain.profile.WorkActivity
import app.hexavore.domain.reminder.ReminderSettings
import app.hexavore.domain.time.Clock
import app.hexavore.domain.usecase.CalculateDailyGoal
import app.hexavore.domain.usecase.GoalRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Les cinq étapes et le calcul qu'elles alimentent, refait à chaque réponse (un seul
 * calcul). Rien n'est écrit avant la fin.
 */
@HiltViewModel
internal class OnboardingViewModel @Inject constructor(
    private val profiles: Profiles,
    private val weights: WeightLog,
    private val goals: Goals,
    private val calculate: CalculateDailyGoal,
    private val clock: Clock,
    private val ids: IdGenerator,
    private val reminders: ReminderSettings,
    savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    /**
     * Les réponses et l'étape, gardées à travers la mort du processus.
     */
    private val memory = FormMemory(savedStateHandle, MEMORY_KEY, OnboardingMemory.serializer())

    private val state = MutableStateFlow(recalled() ?: OnboardingUiState(today = clock.today()))
    val uiState: StateFlow<OnboardingUiState> = state

    /** Vrai une fois l'onboarding enregistré. */
    private var finished = false

    init {
        // Gardes jusqu'a l'enregistrement.
        viewModelScope.launch {
            state.collect { current -> if (!finished) memory.keep(OnboardingMemory.of(current)) }
        }
    }

    /** Les réponses, en bloc. « Maintenir » efface poids cible et échéance. */
    fun onAnswers(answers: OnboardingAnswers) {
        val cleaned = if (answers.strategy == GoalStrategy.MAINTAIN) {
            answers.copy(targetWeightKg = null, targetDate = null)
        } else {
            answers
        }
        state.update { it.copy(answers = cleaned).recalculated() }
    }

    /** Se caler sur la date atteignable que les garde-fous ont calculée. */
    fun onUseReachableDate() {
        val date = state.value.plan?.reachableOn ?: return
        onAnswers(state.value.answers.copy(targetDate = date))
    }

    fun onNext() {
        val current = state.value
        if (!current.canContinue) return
        val next = OnboardingStep.entries.getOrNull(current.step.index + 1) ?: return
        state.value = current.copy(step = next).recalculated()
    }

    fun onBack() {
        val previous = OnboardingStep.entries.getOrNull(state.value.step.index - 1) ?: return
        state.value = state.value.copy(step = previous)
    }

    /**
     * Enregistre le profil, la pesée, puis le premier objectif, qui en découle. La question
     * des notifications est notée posée d'abord, même si l'écriture échoue : sinon
     * l'accueil la reposait.
     */
    fun onFinish(onDone: () -> Unit) {
        val answers = state.value.answers
        val plan = state.value.plan ?: return
        state.update { it.copy(saving = true, failed = false) }

        viewModelScope.launch {
            runCatching { reminders.markPermissionAsked() }
            val outcome = runCatching {
                profiles.save(answers.toProfile(clock.today()))
                weights.record(WeightEntry(clock.today(), answers.weightOrDefault()))
                goals.replace(
                    Goal(
                        id = GoalId(ids.next()),
                        startedAt = clock.today(),
                        origin = GoalOrigin.CALCULATED,
                        strategy = answers.strategy ?: GoalStrategy.MAINTAIN,
                        targetWeightKg = answers.targetWeightKg,
                        targetDate = answers.targetDate,
                        daily = plan.goal,
                    ),
                )
            }
            if (outcome.isSuccess) {
                finished = true
                memory.forget()
            }
            state.update { it.copy(saving = false, failed = outcome.isFailure) }
            if (outcome.isSuccess) onDone()
        }
    }

    private fun OnboardingUiState.recalculated(): OnboardingUiState =
        copy(plan = calculate(answers.toProfile(clock.today()), answers.toRequest()))

    /** L'onboarding tel qu'Android l'avait quand il a tué l'application, plan recalculé. */
    private fun recalled(): OnboardingUiState? = memory.recall()?.let { kept ->
        runCatching { kept.applyTo(OnboardingUiState(today = clock.today())).recalculated() }.getOrNull()
    }

    private companion object {
        const val MEMORY_KEY = "hexavore.onboarding.memory"
    }
}

/**
 * Le profil tiré des réponses. Un champ encore nul retombe sur le choix le moins engageant
 * (activité la plus basse, moyenne des deux formules).
 */
internal fun OnboardingAnswers.toProfile(today: LocalDate) = UserProfile(
    birthDate = birthDate ?: today.minusYears(DEFAULT_AGE),
    sex = sex ?: Sex.UNSPECIFIED,
    heightCm = heightCm ?: DEFAULT_HEIGHT_CM,
    activity = Activity(work = work ?: WorkActivity.DESK, sessions = sessions),
)

internal fun OnboardingAnswers.toRequest() = GoalRequest(
    strategy = strategy ?: GoalStrategy.MAINTAIN,
    currentWeightKg = weightOrDefault(),
    targetWeightKg = targetWeightKg,
    targetDate = targetDate,
)

internal fun OnboardingAnswers.weightOrDefault() = currentWeightKg ?: DEFAULT_WEIGHT_KG

private const val DEFAULT_AGE = 30L
private const val DEFAULT_HEIGHT_CM = 170.0
private const val DEFAULT_WEIGHT_KG = 70.0
