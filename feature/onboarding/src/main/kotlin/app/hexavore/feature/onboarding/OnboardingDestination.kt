package app.hexavore.feature.onboarding

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** Les cinq étapes, comme destination. Aucun argument. */
@Serializable
data object OnboardingDestination

/** Déclare l'onboarding. [onDone] est une sortie : pas de dépendance à `:feature:home`. */
fun NavGraphBuilder.onboardingScreen(onDone: () -> Unit) {
    composable<OnboardingDestination> {
        OnboardingRoute(onDone = onDone)
    }
}
