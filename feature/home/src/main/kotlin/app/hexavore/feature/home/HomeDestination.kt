package app.hexavore.feature.home

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
fun NavGraphBuilder.homeScreen(routes: HomeRoutes, entryRequest: EntryRequest = EntryRequest()) {
    composable<HomeDestination> { HomeRoute(routes = routes, entryRequest = entryRequest) }
}

/**
 * Une demande venue d'ailleurs (le bouton « Noter » d'un rappel) : ouvrir la barre de
 * saisie, une fois. Sans clé d'IA, le champ est verrouillé : c'est le menu « + » qui s'ouvre.
 * Un état observé, pas une valeur : le graphe de navigation ne se reconstruit pas.
 */
@Stable
class EntryRequest {
    var pending: Boolean by mutableStateOf(false)
        private set

    fun request() {
        pending = true
    }

    internal fun handled() {
        pending = false
    }
}
