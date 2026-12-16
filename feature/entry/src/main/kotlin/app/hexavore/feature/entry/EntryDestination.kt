package app.hexavore.feature.entry

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.food.FoodId
import kotlinx.serialization.Serializable

/**
 * L'écran de validation. `dishId` nul : nouvelle saisie ; `foodId` : elle démarre sur une
 * fiche. L'écran ne lit ni l'un ni l'autre : le `ViewModel` en fait un brouillon. Des
 * identifiants, pas le brouillon : une route est sérialisée.
 */
@Serializable
data class EntryDestination(
    val dishId: String? = null,
    val foodId: String? = null,
    /** Le favori à rejouer, quand la saisie part de la liste des favoris. */
    val favoriteId: String? = null,
    /** Un plat passé à noter de nouveau aujourd'hui, depuis « Comme hier » d'un rappel. */
    val againDishId: String? = null,
    /**
     * La fiche d'un produit scanné, déjà au catalogue. À part de [foodId] parce que la
     * source du plat diffère (`BARCODE`).
     */
    val scannedFoodId: String? = null,
    /**
     * `true` quand le brouillon attend dans le dépôt des propositions, `PendingProposal`
     * (une proposition ne tient pas dans une route).
     */
    val proposal: Boolean = false,
    /**
     * `true` pour modifier le favori lui-même : enregistrer le réécrit et n'ajoute rien au
     * journal.
     */
    val editingFavorite: Boolean = false,
) {
    companion object {
        /**
         * Le nom de l'argument dans le `SavedStateHandle`, lu sur la propriété. `toRoute`
         * construirait un `Bundle`, impossible dans un test JVM.
         */
        internal val DISH_ID: String = EntryDestination::dishId.name

        /** Idem, pour la fiche d'où part une saisie neuve. */
        internal val FOOD_ID: String = EntryDestination::foodId.name

        /** Idem, pour le favori qu'une saisie rejoue. */
        internal val FAVORITE_ID: String = EntryDestination::favoriteId.name

        /** Idem, pour le plat qu'une saisie reprend comme neuf. */
        internal val AGAIN_DISH_ID: String = EntryDestination::againDishId.name

        /** Idem, pour le mode qui modifie le favori au lieu de le rejouer. */
        internal val EDITING_FAVORITE: String = EntryDestination::editingFavorite.name

        /** Idem, pour le produit qu'un scan vient de verser au catalogue. */
        internal val SCANNED_FOOD_ID: String = EntryDestination::scannedFoodId.name

        /** Idem, pour la proposition qui attend dans le dépôt. */
        internal val PROPOSAL: String = EntryDestination::proposal.name

        /**
         * La clé où la recherche dépose la fiche choisie. Elle se lit sur le
         * `NavBackStackEntry`, jamais dans le `ViewModel` : leurs `SavedStateHandle` sont
         * deux objets différents, et le second ne la voyait pas.
         */
        const val PICKED_FOOD: String = "picked_food"
    }
}

/** Ouvre une saisie neuve, ou la modification d'un plat existant. */
fun NavController.navigateToEntry(dishId: DishId? = null) {
    navigate(EntryDestination(dishId = dishId?.value))
}

/** Ouvre une saisie neuve, préremplie depuis une fiche d'aliment. */
fun NavController.navigateToEntryForFavorite(favoriteId: FavoriteDishId) {
    navigate(EntryDestination(favoriteId = favoriteId.value))
}

/** Ouvre une saisie neuve, préremplie du plat donné : on valide, rien ne s'écrit seul. */
fun NavController.navigateToEntryAgain(dishId: DishId) {
    navigate(EntryDestination(againDishId = dishId.value))
}

/** Ouvre le favori lui-même, pour le corriger. */
fun NavController.navigateToFavoriteEditor(favoriteId: FavoriteDishId) {
    navigate(EntryDestination(favoriteId = favoriteId.value, editingFavorite = true))
}

fun NavController.navigateToEntryFor(foodId: FoodId) {
    navigate(EntryDestination(foodId = foodId.value))
}

/** Ouvre la validation sur la proposition déjà déposée. */
fun NavController.navigateToEntryForProposal() {
    navigate(EntryDestination(proposal = true))
}

/** Ouvre une saisie neuve sur un produit scanné : même écran, autre pastille. */
fun NavController.navigateToEntryForScan(foodId: FoodId) {
    navigate(EntryDestination(scannedFoodId = foodId.value))
}

/** Déclare l'écran dans un graphe. */
fun NavGraphBuilder.entryScreen(onAddFood: () -> Unit, onClose: () -> Unit) {
    composable<EntryDestination> { entry ->
        val handle = entry.savedStateHandle
        val picked by handle
            .getStateFlow<String?>(EntryDestination.PICKED_FOOD, null)
            .collectAsStateWithLifecycle()

        EntryRoute(
            pickedFood = picked?.let(::FoodId),
            onPickedFoodHandled = { handle[EntryDestination.PICKED_FOOD] = null },
            onAddFood = onAddFood,
            onClose = onClose,
        )
    }
}

/**
 * L'écran quitté reste peint dessous quand on va vers la validation, sinon [otherwise] : la
 * validation ne peint rien le temps de se composer, et l'on voyait un aplat noir.
 */
fun AnimatedContentTransitionScope<NavBackStackEntry>.keptUnderEntry(otherwise: ExitTransition): ExitTransition =
    if (targetState.destination.hasRoute<EntryDestination>()) ExitTransition.KeepUntilTransitionsFinished else otherwise
