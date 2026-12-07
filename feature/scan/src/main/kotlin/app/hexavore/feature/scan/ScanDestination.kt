package app.hexavore.feature.scan

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.hexavore.domain.food.Barcode
import app.hexavore.domain.food.FoodId
import kotlinx.serialization.Serializable

/** Le scan, sans argument. */
@Serializable
data object ScanDestination

/** Ouvre la modale de scan. */
fun NavController.navigateToScan() {
    navigate(ScanDestination)
}

/**
 * Déclare l'écran : produit trouvé vers la validation, produit absent vers la création
 * (avec son code), « chercher par nom » vers la recherche.
 */
fun NavGraphBuilder.scanScreen(
    onProduct: (FoodId) -> Unit,
    onCreateFood: (Barcode) -> Unit,
    onSearchByName: () -> Unit,
    onClose: () -> Unit,
) {
    composable<ScanDestination> {
        ScanRoute(
            onProduct = onProduct,
            onCreateFood = onCreateFood,
            onSearchByName = onSearchByName,
            onClose = onClose,
        )
    }
}
