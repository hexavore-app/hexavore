package app.hexavore.feature.onboarding

import androidx.compose.runtime.Immutable

/**
 * Ce que l'onboarding peut déclencher : une sortie pour les réponses (l'étape rend l'objet
 * modifié), et un nom pour chaque geste.
 */
@Immutable
internal data class OnboardingActions(
    val onAnswers: (OnboardingAnswers) -> Unit,
    val onUseReachableDate: () -> Unit,
    val onNext: () -> Unit,
    val onBack: () -> Unit,
    val onFinish: () -> Unit,
    /** « J'ai déjà une sauvegarde », à la première étape : vers la restauration. */
    val onRestore: () -> Unit,
)
