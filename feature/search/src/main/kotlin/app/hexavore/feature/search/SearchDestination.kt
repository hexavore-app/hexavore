package app.hexavore.feature.search

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.food.Barcode
import app.hexavore.domain.food.FoodId
import kotlinx.serialization.Serializable

/**
 * La recherche, seul point d'entrée d'une saisie (la saisie manuelle en est une branche).
 * [addToDraft] dit à qui rendre le choix : commencer un plat, ou ajouter une ligne.
 */
@Serializable
data class SearchDestination(val addToDraft: Boolean = false)

/** Le formulaire d'aliment personnel, avec le nom tapé dans la recherche. */
@Serializable
data class CustomFoodDestination(
    val name: String = "",
    val addToDraft: Boolean = false,
    /** Le code-barres, depuis un scan infructueux : la fiche créée sera scannable. */
    val barcode: String? = null,
) {
    internal companion object {
        /** Le nom de l'argument dans le `SavedStateHandle`, lu sur la propriété. */
        val NAME: String = CustomFoodDestination::name.name

        /** Idem, pour le code lu quand le formulaire vient d'un scan. */
        val BARCODE: String = CustomFoodDestination::barcode.name
    }
}

/** Les plats favoris, sans argument. */
@Serializable
data object FavoritesDestination

/** Ouvre la liste des plats favoris. */
fun NavController.navigateToFavorites() {
    navigate(FavoritesDestination)
}

/** Ouvre la recherche pour commencer un plat. */
fun NavController.navigateToSearch() {
    navigate(SearchDestination(addToDraft = false))
}

/** Ouvre la recherche pour ajouter une ligne au plat en cours de saisie. */
fun NavController.navigateToSearchForDraft() {
    navigate(SearchDestination(addToDraft = true))
}

/** Ouvre la saisie manuelle, nom prérempli. */
fun NavController.navigateToManualEntry(name: String, addToDraft: Boolean) {
    navigate(CustomFoodDestination(name = name, addToDraft = addToDraft))
}

/** Ouvre la saisie manuelle depuis un scan infructueux, code-barres conservé. */
fun NavController.navigateToManualEntryFor(barcode: Barcode) {
    navigate(CustomFoodDestination(barcode = barcode.value))
}

/**
 * Déclare les deux écrans. [onPick] reçoit la fiche et la façon de la rendre : créer puis
 * utiliser mène au même endroit.
 */
fun NavGraphBuilder.searchScreens(
    onPick: (FoodId, addToDraft: Boolean) -> Unit,
    onManualEntry: (name: String, addToDraft: Boolean) -> Unit,
    onPickFavorite: (FavoriteDishId) -> Unit,
    onEditFavorite: (FavoriteDishId) -> Unit,
    onClose: () -> Unit,
) {
    composable<FavoritesDestination> {
        FavoritesRoute(onPick = onPickFavorite, onEdit = onEditFavorite, onClose = onClose)
    }
    composable<SearchDestination> { entry ->
        val addToDraft = entry.toRoute<SearchDestination>().addToDraft
        SearchRoute(
            onPick = { foodId -> onPick(foodId, addToDraft) },
            onManualEntry = { name -> onManualEntry(name, addToDraft) },
            onClose = onClose,
        )
    }
    composable<CustomFoodDestination> { entry ->
        val addToDraft = entry.toRoute<CustomFoodDestination>().addToDraft
        CustomFoodRoute(onSaved = { foodId -> onPick(foodId, addToDraft) }, onClose = onClose)
    }
}
