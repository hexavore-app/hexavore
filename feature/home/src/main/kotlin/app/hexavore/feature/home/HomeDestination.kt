package app.hexavore.feature.home

import androidx.compose.runtime.Immutable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.hexavore.domain.diary.DishId
import kotlinx.serialization.Serializable

/** L'accueil, comme destination. Aucun argument : c'est l'écran de départ. */
@Serializable
data object HomeDestination

/**
 * Les sorties de l'accueil, que `:app` relie : le module ne dépend d'aucun autre
 * `:feature`.
 */
@Immutable
data class HomeRoutes(
    val onAddDish: () -> Unit,
    val onScan: () -> Unit,
    val onAnalyse: () -> Unit,
    val onShoot: () -> Unit,
    /**
     * Vers la validation, quand la barre du bas a obtenu une proposition (elle attend dans
     * le dépôt).
     */
    val onProposal: () -> Unit,
    val onEditDish: (DishId) -> Unit,
    val onSetUpGoal: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onConfigureAi: () -> Unit,
    val onOpenFavorites: () -> Unit,
    val onOpenWeight: () -> Unit,
    /** Vers l'ecran de progression, depuis le bandeau de tete. */
    val onOpenProgress: () -> Unit,
)

/**
 * Declare l'accueil. Une seule destination : il porte une date, et changer de jour ne
 * navigue pas.
 */
fun NavGraphBuilder.homeScreen(routes: HomeRoutes) {
    composable<HomeDestination> { HomeRoute(routes = routes) }
}
