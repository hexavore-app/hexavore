package app.hexavore.feature.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.core.ui.FormMemory
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.goal.GoalOrigin
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.goal.Goals
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.profile.Profiles
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.profile.WeeklySessions
import app.hexavore.domain.profile.WeightLog
import app.hexavore.domain.time.Clock
import app.hexavore.domain.usecase.CalculateDailyGoal
import app.hexavore.domain.usecase.GoalRevision
import app.hexavore.domain.usecase.ReviseGoal
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Relire son profil, le corriger, voir l'objectif suivre. Profil, pesée et objectif sont
 * lus une fois, pas observés : une écriture ferait reculer une saisie en cours. Le plan est
 * calculé dans les deux modes.
 */
@HiltViewModel
internal class ProfileViewModel @Inject constructor(
    private val profiles: Profiles,
    private val weights: WeightLog,
    private val goals: Goals,
    private val calculate: CalculateDailyGoal,
    private val reviseGoal: ReviseGoal,
    clock: Clock,
    savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    private val state = MutableStateFlow(ProfileUiState(today = clock.today()))
    val uiState: StateFlow<ProfileUiState> = state

    /**
     * Les corrections non enregistrées, à travers la mort du processus. L'objectif
     * enregistré se relit dans la base.
     */
    private val memory = FormMemory(savedStateHandle, MEMORY_KEY, ProfileMemory.serializer())

    /** Vrai une fois les corrections enregistrées : il n'y a plus rien à rendre. */
    private var written = false

    init {
        viewModelScope.launch {
            val outcome = runCatching { read() }
            val kept = memory.recall()?.let { runCatching { it.toForm() }.getOrNull() }
            state.update { current ->
                outcome.fold(
                    onSuccess = { lu ->
                        current
                            .copy(
                                loaded = true,
                                form = kept ?: lu.form,
                                editing = kept != null,
                                saved = lu.goal,
                                units = lu.units,
                            )
                            .planned(calculate)
                    },
                    // Un echec de lecture se dit : un formulaire vide ecraserait le profil.
                    onFailure = { current.copy(loaded = true, unreadable = true) },
                )
            }
        }
        viewModelScope.launch {
            state.collect { current ->
                if (current.loaded && current.editing && !written) memory.keep(ProfileMemory.of(current.form))
            }
        }
    }

    /** Le crayon. C'est la seule porte vers la modification, switch de mode compris. */
    fun onEdit() {
        state.update { it.copy(editing = true) }
    }

    /** Les réponses, remplacées en bloc. « Maintenir » efface le poids visé et l'échéance. */
    fun onForm(form: ProfileForm) {
        val cleaned = if (form.strategy == GoalStrategy.MAINTAIN) {
            form.copy(targetWeightKg = null, targetDate = null)
        } else {
            form
        }
        state.update { it.copy(form = cleaned.confirmedFor(it.form)).planned(calculate) }
    }

    /**
     * Calculé ou manuel. Le manuel part des chiffres affichés ; revenir au calcul les
     * jette.
     */
    fun onManual(manual: Boolean) {
        state.update { current ->
            val macros = if (manual) current.plan?.goal.toMacros() else emptyMap()
            current.copy(form = current.form.copy(manual = manual, macros = macros))
        }
    }

    fun onMacroChange(macro: Macro, value: Double?) {
        state.update { it.copy(form = it.form.copy(macros = it.form.macros + (macro to value))) }
    }

    /**
     * Demande à enregistrer. Si les six chiffres changent, la boîte les montre avant
     * d'écrire ; sinon l'écriture part.
     */
    fun onSave(onDone: () -> Unit) {
        val current = state.value
        val next = current.daily?.takeIf { current.canSave } ?: return
        if (next == current.saved) write(next, onDone) else state.update { it.copy(pending = next) }
    }

    fun onConfirm(onDone: () -> Unit) {
        val pending = state.value.pending ?: return
        state.update { it.copy(pending = null) }
        write(pending, onDone)
    }

    /** Renoncer à la confirmation ramène au formulaire, corrections intactes. */
    fun onDismissConfirmation() {
        state.update { it.copy(pending = null) }
    }

    private fun write(daily: DailyGoal, onDone: () -> Unit) {
        val revision = state.value.revisionFor(daily) ?: return
        state.update { it.copy(saving = true, failed = false) }

        viewModelScope.launch {
            val outcome = runCatching { reviseGoal(revision) }
            if (outcome.isSuccess) {
                written = true
                memory.forget()
            }
            state.update { it.copy(saving = false, failed = outcome.isFailure) }
            if (outcome.isSuccess) onDone()
        }
    }

    /** Ce qu'une lecture rapporte : le formulaire, l'objectif enregistré, et les unités. */
    private data class Loaded(val form: ProfileForm, val goal: DailyGoal?, val units: UnitSystem)

    private suspend fun read(): Loaded {
        val profile = profiles.observeProfile().first()
        val weight = weights.observeLatest().first()
        val goal = goals.observeCurrent().first()

        val form = ProfileForm(
            birthDate = profile?.birthDate,
            sex = profile?.sex,
            heightCm = profile?.heightCm,
            // La derniere pesee, pas le profil.
            currentWeightKg = weight?.weightKg,
            work = profile?.activity?.work,
            sessions = profile?.activity?.sessions ?: WeeklySessions.NONE,
            strategy = goal?.strategy,
            targetWeightKg = goal?.targetWeightKg,
            targetDate = goal?.targetDate,
            manual = goal?.origin == GoalOrigin.MANUAL,
            macros = if (goal?.origin == GoalOrigin.MANUAL) goal.daily.toMacros() else emptyMap(),
        )
        return Loaded(form, goal?.daily, profile?.unitSystem ?: UnitSystem.METRIC)
    }

    private companion object {
        const val MEMORY_KEY = "hexavore.profile.memory"
    }
}

/** Ce que le calcul propose, même en manuel, ou `null` s'il manque une réponse. */
private fun ProfileUiState.planned(calculate: CalculateDailyGoal): ProfileUiState {
    val profile = form.toProfile()
    val request = form.toRequest()
    return copy(plan = if (profile != null && request != null) calculate(profile, request) else null)
}

private fun ProfileUiState.revisionFor(daily: DailyGoal): GoalRevision? {
    val profile = form.toProfile()
    val request = form.toRequest()
    return if (profile != null && request != null) {
        GoalRevision(profile = profile, request = request, daily = daily, origin = origin)
    } else {
        null
    }
}

private fun DailyGoal?.toMacros(): Map<Macro, Double?> =
    this?.let { goal -> Macro.entries.associateWith { goal[it] } }.orEmpty()

/** La confirmation d'une échéance trop rapide ne survit qu'à elle-même : tout autre changement l'efface. */
private fun ProfileForm.confirmedFor(before: ProfileForm): ProfileForm =
    if (copy(fastDateKept = false) == before.copy(fastDateKept = false)) this else copy(fastDateKept = false)
