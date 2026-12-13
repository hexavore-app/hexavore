package app.hexavore.feature.settings

import androidx.compose.runtime.Immutable
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.goal.GoalOrigin
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.goal.TargetProblem
import app.hexavore.domain.goal.checkTarget
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.profile.Activity
import app.hexavore.domain.profile.BodyMeasure
import app.hexavore.domain.profile.Sex
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.profile.UserProfile
import app.hexavore.domain.profile.WeeklySessions
import app.hexavore.domain.profile.WorkActivity
import app.hexavore.domain.profile.implausibleMeasure
import app.hexavore.domain.usecase.GoalPlan
import app.hexavore.domain.usecase.GoalRequest
import java.time.LocalDate

/**
 * Ce que l'écran affiche et laisse corriger. Tout est nullable : un champ se vide. [manual]
 * décide d'où viennent les six chiffres.
 */
@Immutable
internal data class ProfileForm(
    val birthDate: LocalDate? = null,
    val sex: Sex? = null,
    val heightCm: Double? = null,
    val currentWeightKg: Double? = null,
    /** Le métier, et le sport qui s'y ajoute.
     *
     */
    val work: WorkActivity? = null,
    val sessions: WeeklySessions = WeeklySessions.NONE,
    val strategy: GoalStrategy? = null,
    val targetWeightKg: Double? = null,
    val targetDate: LocalDate? = null,
    val manual: Boolean = false,
    /** Les six chiffres saisis, en mode manuel. Une valeur nulle est un champ vidé. */
    val macros: Map<Macro, Double?> = emptyMap(),
    /** L'échéance trop rapide est gardée en connaissance de cause. Tout autre changement l'efface. */
    val fastDateKept: Boolean = false,
) {
    /**
     * Ce sans quoi aucun calcul n'est possible. La même règle que l'onboarding, dupliquée :
     * son type porte d'autres champs.
     */
    val identityComplete: Boolean
        get() = birthDate != null && sex != null && heightCm != null && currentWeightKg != null

    /** Exigés en calculé (sinon « perdre du poids » donnerait un maintien), pas en manuel. */
    val horizonRequired: Boolean get() = !manual && strategy != null && strategy != GoalStrategy.MAINTAIN

    val horizonComplete: Boolean get() = !horizonRequired || (targetWeightKg != null && targetDate != null)

    /**
     * Ce que le poids visé a de faux pour la stratégie, ou `null`. Jugé aussi en manuel :
     * il trace la trajectoire du journal de poids.
     */
    val targetProblem: TargetProblem?
        get() {
            val chosen = strategy
            val height = heightCm
            val current = currentWeightKg
            return if (chosen == null || height == null || current == null) {
                null
            } else {
                checkTarget(chosen, height, current, targetWeightKg)
            }
        }

    /** Les six chiffres saisis, ou `null` si l'un d'eux manque. */
    fun typedGoal(): DailyGoal? = Macro.entries.fold<Macro, DailyGoal?>(EMPTY_GOAL) { goal, macro ->
        goal?.let { current -> macros[macro]?.let { current.with(macro, it) } }
    }
}

private val EMPTY_GOAL = DailyGoal(kcal = 0.0, protein = 0.0, carbs = 0.0, sugars = 0.0, fat = 0.0, fiber = 0.0)

/**
 * Ce qui empêche d'enregistrer. [AGE], [HEIGHT], [WEIGHT] et [TARGET] disent qu'une valeur
 * est invraisemblable, pas qu'elle manque.
 */
internal enum class ProfileBlocker {
    IDENTITY,
    AGE,
    HEIGHT,
    WEIGHT,
    ACTIVITY,
    STRATEGY,
    TARGET,
    HORIZON,
    EMPTY_MACRO,

    /** L'échéance devance le rythme sain et n'a pas été confirmée. */
    PACE,
}

/**
 * L'état de « Profil et objectifs ». [editing] : on consulte par défaut. [plan] est `null`
 * tant qu'un champ manque, et reste calculé en manuel pour pouvoir y revenir.
 */
@Immutable
internal data class ProfileUiState(
    /** La journée de l'horloge, portée par l'état plutôt que relue par l'écran. */
    val today: LocalDate,
    val loaded: Boolean = false,
    /** La lecture du profil ou de l'objectif a échoué. */
    val unreadable: Boolean = false,
    val editing: Boolean = false,
    /** Le système d'unités du profil lu. */
    val units: UnitSystem = UnitSystem.METRIC,
    val form: ProfileForm = ProfileForm(),
    /** Les six chiffres tels qu'ils sont **enregistrés**. Ce à quoi la confirmation compare. */
    val saved: DailyGoal? = null,
    val plan: GoalPlan? = null,
    /** La correction en attente de confirmation, `null` le reste du temps. */
    val pending: DailyGoal? = null,
    val saving: Boolean = false,
    val failed: Boolean = false,
) {
    /** Ce qui manque, ou `null`. Le `ViewModel` et l'écran lisent cette seule règle. */
    val blocker: ProfileBlocker?
        get() = form.identityBlocker(today) ?: form.choicesBlocker() ?: ProfileBlocker.PACE.takeIf { paceUnconfirmed }

    /** En calculé, l'échéance devance le rythme sain et n'a pas été confirmée. */
    val paceUnconfirmed: Boolean
        get() = form.outpaces(plan) && !form.fastDateKept

    val canSave: Boolean get() = blocker == null && !saving

    /** Les six chiffres enregistrés : la saisie en manuel, le calcul sinon. */
    val daily: DailyGoal? get() = if (form.manual) form.typedGoal() else plan?.goal

    val origin: GoalOrigin get() = if (form.manual) GoalOrigin.MANUAL else GoalOrigin.CALCULATED
}

/**
 * « Vous » : rien ne doit manquer, puis tout doit tenir. Une naissance hors des bornes
 * actuelles se dit ici.
 */
private fun ProfileForm.identityBlocker(today: LocalDate): ProfileBlocker? = if (!identityComplete) {
    ProfileBlocker.IDENTITY
} else {
    when (implausibleMeasure(birthDate, heightCm, currentWeightKg, today)) {
        BodyMeasure.BIRTH_DATE -> ProfileBlocker.AGE
        BodyMeasure.HEIGHT -> ProfileBlocker.HEIGHT
        BodyMeasure.WEIGHT -> ProfileBlocker.WEIGHT
        null -> null
    }
}

/** L'activité, la stratégie, le poids visé et l'échéance, puis les six chiffres saisis. */
private fun ProfileForm.choicesBlocker(): ProfileBlocker? = when {
    work == null -> ProfileBlocker.ACTIVITY
    strategy == null -> ProfileBlocker.STRATEGY
    targetProblem != null -> ProfileBlocker.TARGET
    !horizonComplete -> ProfileBlocker.HORIZON
    manual && typedGoal() == null -> ProfileBlocker.EMPTY_MACRO
    else -> null
}

/** En calculé, sur un poids visé valable, l'échéance devance le rythme sain du [plan]. */
internal fun ProfileForm.outpaces(plan: GoalPlan?): Boolean =
    !manual && targetProblem == null && plan?.outpaces(targetDate) == true

/** `null` tant qu'une réponse manque : le calcul n'invente pas de défaut. */
internal fun ProfileForm.toProfile(): UserProfile? = when {
    birthDate == null || sex == null -> null
    heightCm == null || work == null -> null
    else -> UserProfile(
        birthDate = birthDate,
        sex = sex,
        heightCm = heightCm,
        activity = Activity(work = work, sessions = sessions),
    )
}

/**
 * La demande, avec le poids visé et l'échéance même en manuel (la trajectoire du journal de
 * poids).
 */
internal fun ProfileForm.toRequest(): GoalRequest? =
    if (currentWeightKg != null && strategy != null && horizonComplete) {
        GoalRequest(
            strategy = strategy,
            currentWeightKg = currentWeightKg,
            targetWeightKg = targetWeightKg,
            targetDate = targetDate,
        )
    } else {
        null
    }
