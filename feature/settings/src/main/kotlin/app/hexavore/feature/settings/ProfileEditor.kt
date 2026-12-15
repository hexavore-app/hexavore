package app.hexavore.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.hexavore.core.designsystem.component.BirthDateField
import app.hexavore.core.designsystem.component.BodyWeightField
import app.hexavore.core.designsystem.component.HeightFields
import app.hexavore.core.designsystem.component.NeonChip
import app.hexavore.core.designsystem.component.heightProblem
import app.hexavore.core.designsystem.component.rememberHaptics
import app.hexavore.core.designsystem.component.targetProblem
import app.hexavore.core.designsystem.component.weightProblem
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.goal.GoalHorizon
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.profile.Sex
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.profile.WeeklySessions
import app.hexavore.domain.profile.WorkActivity
import app.hexavore.domain.profile.kilogramsToPounds
import app.hexavore.domain.usecase.GoalPlan
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/** Le formulaire, une fois le crayon ouvert. */
@Composable
internal fun ProfileEditor(state: ProfileUiState, actions: ProfileActions) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        Body(stringResource(R.string.profile_history_note))
        YouSection(state.form, state.today, state.units, actions.onForm)
        ActivitySection(state.form, actions.onForm)
        ObjectiveSection(state.form, state.today, state.plan, state.units, actions.onForm)
        CountersSection(state, actions)
        if (state.failed) Body(stringResource(R.string.profile_save_failed))
    }
}

/**
 * « Vous » : les quatre réponses du calcul. Le poids est la dernière pesée ; le corriger
 * enregistre une pesée du jour. Mêmes bornes et phrases que l'onboarding.
 */
@Composable
private fun YouSection(form: ProfileForm, today: LocalDate, units: UnitSystem, onForm: (ProfileForm) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionTitle(stringResource(R.string.profile_you_title))

        BirthDateField(
            value = form.birthDate,
            onValueChange = { onForm(form.copy(birthDate = it)) },
            label = stringResource(R.string.profile_birth_date),
            today = today,
            modifier = Modifier.fillMaxWidth(),
        )

        Body(stringResource(R.string.profile_sex_label))
        ChoiceColumn(
            options = Sex.entries,
            selected = form.sex,
            label = { stringResource(it.labelRes) },
            onSelect = { onForm(form.copy(sex = it)) },
        )
        if (form.sex == Sex.UNSPECIFIED) Body(stringResource(R.string.profile_sex_unspecified_note))

        HeightFields(
            centimetres = form.heightCm,
            units = units,
            label = stringResource(R.string.profile_height),
            onCentimetres = { onForm(form.copy(heightCm = it)) },
            problem = heightProblem(form.heightCm, units),
        )
        BodyWeightField(
            kilograms = form.currentWeightKg,
            units = units,
            label = stringResource(R.string.profile_weight),
            onKilograms = { onForm(form.copy(currentWeightKg = it)) },
            problem = weightProblem(form.currentWeightKg, form.heightCm, units),
        )
        Body(stringResource(R.string.profile_weight_note))
    }
}

/** « Votre activité » : le métier, puis le sport. */
@Composable
private fun ActivitySection(form: ProfileForm, onForm: (ProfileForm) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Body(stringResource(R.string.profile_privacy))
        SectionTitle(stringResource(R.string.profile_work_title))
        Body(stringResource(R.string.profile_work_body))
        ChoiceColumn(
            options = WorkActivity.entries,
            selected = form.work,
            label = { stringResource(it.labelRes) },
            onSelect = { onForm(form.copy(work = it)) },
        )

        SectionTitle(stringResource(R.string.profile_sessions_title))
        ChoiceColumn(
            options = (0..WeeklySessions.MAX_SESSIONS).map { WeeklySessions(it) },
            selected = form.sessions,
            label = { sessionLabel(it) },
            onSelect = { onForm(form.copy(sessions = it)) },
        )
    }
}

/**
 * « Votre objectif ». L'échéance est montrée telle quelle (une durée glisserait) ; les
 * pastilles la déplacent. En manuel, ces champs ne pilotent plus que la trajectoire du
 * journal de poids, et une phrase le dit.
 */
@Composable
private fun ObjectiveSection(
    form: ProfileForm,
    today: LocalDate,
    plan: GoalPlan?,
    units: UnitSystem,
    onForm: (ProfileForm) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionTitle(stringResource(R.string.profile_objective_title))

        ChoiceColumn(
            options = GoalStrategy.entries,
            selected = form.strategy,
            label = { stringResource(it.labelRes) },
            onSelect = { onForm(form.copy(strategy = it)) },
        )

        if (form.strategy != null && form.strategy != GoalStrategy.MAINTAIN) {
            if (form.manual) Body(stringResource(R.string.profile_manual_horizon_note))

            BodyWeightField(
                kilograms = form.targetWeightKg,
                units = units,
                label = stringResource(R.string.profile_target_weight),
                onKilograms = { onForm(form.copy(targetWeightKg = it)) },
                problem = targetProblem(form.targetProblem, units),
            )

            form.targetDate?.let { Body(stringResource(R.string.profile_horizon_current, it.formatLong())) }
            Body(stringResource(R.string.profile_horizon_label))
            Horizons(form, today, plan, onForm)

            // Pas de rythme en manuel ni sur un poids vise refuse : il decrirait un autre
            // objectif.
            if (plan != null && !form.manual && form.targetProblem == null) PlanNotes(form, plan, units)

            // Trop rapide : on prend la date atteignable, ou on garde la sienne en le disant.
            if (form.outpaces(plan)) {
                NeonChip(
                    label = stringResource(R.string.profile_keep_fast_date),
                    selected = form.fastDateKept,
                    onClick = { onForm(form.copy(fastDateKept = !form.fastDateKept)) },
                    modifier = Modifier.fillMaxWidth().testTag(SettingsTestTags.PROFILE_KEEP_FAST_DATE),
                )
            }
        }
    }
}

/**
 * Le rythme, la date sûre, les glucides rognés, dans le système choisi. Ou pourquoi il n'y
 * a pas de rythme (dépense sous le plancher).
 */
@Composable
private fun PlanNotes(form: ProfileForm, plan: GoalPlan, units: UnitSystem) {
    val floor = plan.withholdingFloorKcal
    val pace = abs(plan.weeklyWeightChangeKg)
    when {
        floor != null -> Body(stringResource(R.string.profile_no_deficit, plan.tdee.roundToInt(), floor.roundToInt()))
        form.targetDate == null -> Unit
        units == UnitSystem.IMPERIAL -> Body(stringResource(R.string.profile_pace_pounds, kilogramsToPounds(pace)))
        else -> Body(stringResource(R.string.profile_pace, pace))
    }
    plan.reachableOn?.let { Body(stringResource(R.string.profile_capped, it.formatLong())) }
    if (plan.carbsBelowMinimum) Body(stringResource(R.string.profile_carbs_low))
}

@Composable
private fun Horizons(form: ProfileForm, today: LocalDate, plan: GoalPlan?, onForm: (ProfileForm) -> Unit) {
    val chosen = GoalHorizon.of(today, form.targetDate)
    GoalHorizon.entries.forEach { horizon ->
        NeonChip(
            label = stringResource(horizon.labelRes),
            selected = horizon == chosen,
            onClick = { onForm(form.copy(targetDate = horizon.dateFrom(today))) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    // La date des garde-fous a sa pastille, sauf sur un poids vise refuse.
    if (!form.manual && form.targetProblem == null) {
        plan?.reachableOn?.let { date ->
            NeonChip(
                label = stringResource(R.string.profile_horizon_reachable, date.formatLong()),
                selected = form.targetDate == date,
                onClick = { onForm(form.copy(targetDate = date)) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Le switch calculé/manuel. La ligne entière est la cible (une seule pour TalkBack). */
@Composable
internal fun ModeSwitch(manual: Boolean, onManual: (Boolean) -> Unit) {
    val haptics = rememberHaptics()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = manual, role = Role.Switch) {
                haptics.tick()
                onManual(it)
            }
            .minimumInteractiveComponentSize()
            .padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Body(stringResource(R.string.profile_mode_switch))
        // C'est la ligne qui porte le clic.
        Switch(checked = manual, onCheckedChange = null)
    }
}

@Composable
private fun <T> ChoiceColumn(options: List<T>, selected: T?, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        options.forEach { option ->
            NeonChip(
                label = label(option),
                selected = option == selected,
                onClick = { onSelect(option) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
