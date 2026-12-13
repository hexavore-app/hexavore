package app.hexavore.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.component.BirthDateField
import app.hexavore.core.designsystem.component.BodyWeightField
import app.hexavore.core.designsystem.component.HeightFields
import app.hexavore.core.designsystem.component.NeonChip
import app.hexavore.core.designsystem.component.heightProblem
import app.hexavore.core.designsystem.component.targetProblem
import app.hexavore.core.designsystem.component.weightProblem
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.goal.GoalHorizon
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.profile.Sex
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.profile.WorkActivity
import app.hexavore.domain.profile.kilogramsToPounds
import app.hexavore.domain.usecase.GoalPlan
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * **2. Toi.** Naissance, sexe, taille, poids : rien de prérempli, tout exigé et borné (le
 * poids se juge sur la taille).
 */
@Composable
internal fun AboutYouStep(
    answers: OnboardingAnswers,
    today: LocalDate,
    units: UnitSystem,
    onAnswers: (OnboardingAnswers) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        StepTitle(stringResource(R.string.onboarding_you_title))
        // La confidentialite, la ou l'on commence a saisir.
        Body(stringResource(R.string.onboarding_privacy))

        BirthDateField(
            value = answers.birthDate,
            onValueChange = { onAnswers(answers.copy(birthDate = it)) },
            label = stringResource(R.string.onboarding_birth_date),
            today = today,
            modifier = Modifier.fillMaxWidth(),
        )

        Body(stringResource(R.string.onboarding_sex_label))
        ChoiceRow(
            options = Sex.entries,
            selected = answers.sex,
            label = { stringResource(it.labelRes) },
            onSelect = { onAnswers(answers.copy(sex = it)) },
        )
        // La troisieme option applique la moyenne des deux formules, et l'ecran le dit.
        if (answers.sex == Sex.UNSPECIFIED) Body(stringResource(R.string.onboarding_sex_unspecified_note))

        // Les champs du design system, ceux du profil.
        HeightFields(
            centimetres = answers.heightCm,
            units = units,
            label = stringResource(R.string.onboarding_height),
            onCentimetres = { onAnswers(answers.copy(heightCm = it)) },
            problem = heightProblem(answers.heightCm, units),
        )
        BodyWeightField(
            kilograms = answers.currentWeightKg,
            units = units,
            label = stringResource(R.string.onboarding_weight),
            onKilograms = { onAnswers(answers.copy(currentWeightKg = it)) },
            problem = weightProblem(answers.currentWeightKg, answers.heightCm, units),
        )
    }
}

/** **3. Activité.** Le métier, par un exemple concret, puis le sport, en séances. */
@Composable
internal fun ActivityStep(answers: OnboardingAnswers, onAnswers: (OnboardingAnswers) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            StepTitle(stringResource(R.string.onboarding_work_title))
            Body(stringResource(R.string.onboarding_work_body))

            WorkActivity.entries.forEach { work ->
                NeonChip(
                    label = stringResource(work.labelRes),
                    selected = work == answers.work,
                    onClick = { onAnswers(answers.copy(work = work)) },
                    modifier = Modifier.fillMaxWidth().testTag(OnboardingTestTags.work(work)),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            StepTitle(stringResource(R.string.onboarding_sessions_title))
            Body(stringResource(R.string.onboarding_sessions_body))
            SessionPicker(answers.sessions, onPick = { onAnswers(answers.copy(sessions = it)) })
        }
    }
}

/**
 * **4. Objectif.** Trois cartes, puis poids cible et échéance en pastilles (le rythme
 * compte, pas la date). Une quatrième pastille porte la date atteignable calculée par les
 * garde-fous.
 */
@Composable
internal fun ObjectiveStep(
    answers: OnboardingAnswers,
    today: LocalDate,
    units: UnitSystem,
    plan: GoalPlan?,
    onAnswers: (OnboardingAnswers) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        StepTitle(stringResource(R.string.onboarding_objective_title))

        ChoiceRow(
            options = GoalStrategy.entries,
            selected = answers.strategy,
            label = { stringResource(it.labelRes) },
            onSelect = { onAnswers(answers.copy(strategy = it)) },
        )

        if (answers.strategy != null && answers.strategy != GoalStrategy.MAINTAIN) {
            BodyWeightField(
                kilograms = answers.targetWeightKg,
                units = units,
                label = stringResource(R.string.onboarding_target_weight),
                onKilograms = { onAnswers(answers.copy(targetWeightKg = it)) },
                problem = targetProblem(answers.targetProblem, units),
            )

            Body(stringResource(R.string.onboarding_horizon_label))
            val chosen = GoalHorizon.of(today, answers.targetDate)
            GoalHorizon.entries.forEach { horizon ->
                NeonChip(
                    label = stringResource(horizon.labelRes),
                    selected = horizon == chosen,
                    onClick = { onAnswers(answers.copy(targetDate = horizon.dateFrom(today))) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            // La date atteignable, sauf pour un poids vise refuse.
            plan?.reachableOn?.takeIf { answers.targetProblem == null }?.let { date ->
                NeonChip(
                    label = stringResource(R.string.onboarding_horizon_reachable, date.formatLong()),
                    selected = answers.targetDate == date,
                    onClick = { onAnswers(answers.copy(targetDate = date)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // L'apercu de rythme vient du plan, comme l'ecran suivant. Muet sur un poids
            // vise refuse.
            if (answers.targetDate != null && plan != null && answers.targetProblem == null) Pace(plan, units)

            // Trop rapide : on prend la date atteignable, ou on garde la sienne en le disant.
            if (plan != null && plan.outpaces(answers.targetDate) && answers.targetProblem == null) {
                plan.reachableOn?.let { Body(stringResource(R.string.onboarding_capped, it.formatLong())) }
                NeonChip(
                    label = stringResource(R.string.onboarding_keep_fast_date),
                    selected = answers.fastDateKept,
                    onClick = { onAnswers(answers.copy(fastDateKept = !answers.fastDateKept)) },
                    modifier = Modifier.fillMaxWidth().testTag(OnboardingTestTags.KEEP_FAST_DATE),
                )
            }
        }
    }
}

/**
 * Le rythme que l'objectif produit, ou pourquoi il n'y en a pas (dépense déjà sous le
 * plancher).
 */
@Composable
internal fun Pace(plan: GoalPlan, units: UnitSystem) {
    val floor = plan.withholdingFloorKcal
    if (floor != null) {
        Body(stringResource(R.string.onboarding_no_deficit, plan.tdee.roundToInt(), floor.roundToInt()))
    } else {
        val weekly = abs(plan.weeklyWeightChangeKg)
        Body(
            if (units == UnitSystem.IMPERIAL) {
                stringResource(R.string.onboarding_pace_pounds, kilogramsToPounds(weekly))
            } else {
                stringResource(R.string.onboarding_pace, weekly)
            },
        )
    }
}

@Composable
private fun <T> ChoiceRow(options: List<T>, selected: T?, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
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

@Composable
internal fun StepTitle(text: String) {
    Text(text = text, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
internal fun Body(text: String, tag: String? = null) {
    Text(
        text = text,
        modifier = if (tag == null) Modifier else Modifier.testTag(tag),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** « 14 mars 2027 » et non « 2027-03-14 » : l'ISO n'existe que pour le stockage. */
internal fun LocalDate.formatLong(): String = format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

private val Sex.labelRes: Int
    get() = when (this) {
        Sex.MALE -> R.string.onboarding_sex_male
        Sex.FEMALE -> R.string.onboarding_sex_female
        Sex.UNSPECIFIED -> R.string.onboarding_sex_unspecified
    }

private val WorkActivity.labelRes: Int
    get() = when (this) {
        WorkActivity.DESK -> R.string.onboarding_work_desk
        WorkActivity.ON_FEET -> R.string.onboarding_work_on_feet
        WorkActivity.PHYSICAL -> R.string.onboarding_work_physical
        WorkActivity.AT_HOME -> R.string.onboarding_work_at_home
    }

private val GoalStrategy.labelRes: Int
    get() = when (this) {
        GoalStrategy.LOSE -> R.string.onboarding_strategy_lose
        GoalStrategy.MAINTAIN -> R.string.onboarding_strategy_maintain
        GoalStrategy.GAIN -> R.string.onboarding_strategy_gain
    }

private val GoalHorizon.labelRes: Int
    get() = when (this) {
        GoalHorizon.THREE_MONTHS -> R.string.onboarding_horizon_three
        GoalHorizon.SIX_MONTHS -> R.string.onboarding_horizon_six
        GoalHorizon.TWELVE_MONTHS -> R.string.onboarding_horizon_twelve
    }
