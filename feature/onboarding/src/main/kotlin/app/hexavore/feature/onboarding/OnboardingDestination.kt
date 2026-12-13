package app.hexavore.feature.onboarding

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** Les cinq étapes, comme destination. Aucun argument. */
@Serializable
data object OnboardingDestination

/**
 * Déclare l'onboarding. [onDone] et [onRestore] sont des sorties : pas de dépendance à
 * `:feature:home` ni à `:feature:settings`.
 */
fun NavGraphBuilder.onboardingScreen(onDone: () -> Unit, onRestore: () -> Unit) {
    composable<OnboardingDestination> {
        OnboardingRoute(onDone = onDone, onRestore = onRestore)
    }
}
