package app.hexavore.feature.onboarding

import androidx.compose.runtime.Immutable
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.goal.TargetProblem
import app.hexavore.domain.goal.checkTarget
import app.hexavore.domain.profile.BodyMeasure
import app.hexavore.domain.profile.Sex
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.profile.WeeklySessions
import app.hexavore.domain.profile.WorkActivity
import app.hexavore.domain.profile.implausibleMeasure
import app.hexavore.domain.usecase.GoalPlan
import java.time.LocalDate

/** Les cinq étapes, dans l'ordre. */
enum class OnboardingStep {
    /** Nom, la figure des six compteurs, et l'avertissement à accepter. */
    WELCOME,

    /** Date de naissance, sexe, taille, poids actuel. */
    ABOUT_YOU,

    /** Cinq niveaux, chacun décrit par un exemple concret. */
    ACTIVITY,

    /** Perdre / Maintenir / Prendre, puis poids cible et échéance. */
    OBJECTIVE,

    /** Les six chiffres calculés, avec une phrase par compteur. */
    RESULT,
    ;

    val index: Int get() = ordinal

    companion object {
        val COUNT = entries.size
    }
}

/**
 * Ce qui manque pour franchir l'étape, ou ce qui ne tient pas ([AGE], [HEIGHT], [WEIGHT],
 * [TARGET] : une valeur hors de ce qu'un corps peut être). L'écran en fait une phrase.
 */
enum class OnboardingBlocker {
    DISCLAIMER,
    IDENTITY,
    AGE,
    HEIGHT,
    WEIGHT,
    ACTIVITY,
    OBJECTIVE,
    TARGET,

    /** L'échéance est trop rapide : prendre la date atteignable, ou garder la sienne en le disant. */
    PACE,
}

/**
 * Les réponses. Tout est nullable et rien n'est prérempli : un défaut serait accepté par
 * distraction.
 */
@Immutable
data class OnboardingAnswers(
    val disclaimerAccepted: Boolean = false,
    val birthDate: LocalDate? = null,
    val sex: Sex? = null,
    val heightCm: Double? = null,
    val currentWeightKg: Double? = null,
    /** Le métier, seul obligatoire des deux ; zéro séance est une réponse. */
    val work: WorkActivity? = null,
    val sessions: WeeklySessions = WeeklySessions.NONE,
    val strategy: GoalStrategy? = null,
    val targetWeightKg: Double? = null,
    val targetDate: LocalDate? = null,
    /**
     * L'échéance trop rapide est gardée en connaissance de cause. Toute autre réponse qui
     * change l'efface : la confirmation porte sur un plan précis.
     */
    val fastDateKept: Boolean = false,
) {
    /** Ce que l'étape « Vous » demande, et sans quoi aucun calcul n'est possible. */
    val identityComplete: Boolean
        get() = birthDate != null && sex != null && heightCm != null && currentWeightKg != null

    /**
     * Le maintien n'a ni poids cible ni échéance ; les deux autres stratégies les
     * demandent.
     */
    val objectiveComplete: Boolean
        get() = when (strategy) {
            null -> false
            GoalStrategy.MAINTAIN -> true
            else -> targetWeightKg != null && targetDate != null
        }

    /**
     * Ce que le poids visé a de faux pour la stratégie, ou `null`. Calculé ici, pour
     * l'écran et le `ViewModel`.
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
}

/** L'état de l'onboarding. [plan] est recalculé à chaque réponse. */
@Immutable
data class OnboardingUiState(
    /** Aujourd'hui, venu de l'état : les pastilles et les bornes de date en dépendent. */
    val today: LocalDate,
    /**
     * Les unités des champs, celles de la région de l'appareil. Les réponses restent en
     * centimètres et en kilogrammes ; le profil enregistré garde ce choix.
     */
    val units: UnitSystem = UnitSystem.METRIC,
    val step: OnboardingStep = OnboardingStep.WELCOME,
    val answers: OnboardingAnswers = OnboardingAnswers(),
    val plan: GoalPlan? = null,
    val saving: Boolean = false,
    val failed: Boolean = false,
) {
    /**
     * Ce qui manque ici, ou `null`. Aucun « Passer ». Une seule règle, lue par le
     * `ViewModel` (refuser) et l'écran (dire quoi).
     */
    val blocker: OnboardingBlocker?
        get() = when (step) {
            OnboardingStep.WELCOME -> OnboardingBlocker.DISCLAIMER.takeUnless { answers.disclaimerAccepted }
            OnboardingStep.ABOUT_YOU -> answers.identityBlocker(today)
            OnboardingStep.ACTIVITY -> OnboardingBlocker.ACTIVITY.takeIf { answers.work == null }
            OnboardingStep.OBJECTIVE -> answers.objectiveBlocker() ?: paceBlocker()
            OnboardingStep.RESULT -> null
        }

    val canContinue: Boolean get() = blocker == null

    /** L'échéance devance le rythme sain et n'a pas été confirmée. */
    val paceUnconfirmed: Boolean
        get() = plan?.outpaces(answers.targetDate) == true && !answers.fastDateKept

    private fun paceBlocker(): OnboardingBlocker? = OnboardingBlocker.PACE.takeIf { paceUnconfirmed }
}

/** L'étape « Toi » : ce qui manque d'abord, puis ce qui ne tient pas. */
private fun OnboardingAnswers.identityBlocker(today: LocalDate): OnboardingBlocker? = if (!identityComplete) {
    OnboardingBlocker.IDENTITY
} else {
    when (implausibleMeasure(birthDate, heightCm, currentWeightKg, today)) {
        BodyMeasure.BIRTH_DATE -> OnboardingBlocker.AGE
        BodyMeasure.HEIGHT -> OnboardingBlocker.HEIGHT
        BodyMeasure.WEIGHT -> OnboardingBlocker.WEIGHT
        null -> null
    }
}

/**
 * L'étape « Objectif » : le poids visé se juge avant ce qui manque (sinon on demanderait un
 * champ impossible à remplir).
 */
private fun OnboardingAnswers.objectiveBlocker(): OnboardingBlocker? = when {
    targetProblem != null -> OnboardingBlocker.TARGET
    !objectiveComplete -> OnboardingBlocker.OBJECTIVE
    else -> null
}
