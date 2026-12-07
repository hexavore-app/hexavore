package app.hexavore.feature.progress

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** L'écran de progression, comme destination. Aucun argument : il n'y en a qu'un. */
@Serializable
data object ProgressDestination

fun NavController.navigateToProgress() = navigate(ProgressDestination)

/** Déclare la progression : on la regarde, on n'y décide rien. */
fun NavGraphBuilder.progressScreen(onClose: () -> Unit) {
    composable<ProgressDestination> { ProgressRoute(onClose = onClose) }
}
