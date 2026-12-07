package app.hexavore.feature.search

import androidx.compose.runtime.Immutable
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodCategory
import app.hexavore.domain.food.FoodTrait

/** Ce que l'écran de recherche peut déclencher. */
@Immutable
internal data class SearchActions(
    val onQueryChange: (String) -> Unit,
    /** Rend la fiche entière : elle n'est peut-être pas encore au catalogue. */
    val onPick: (Food) -> Unit,
    val onToggleFavorite: (Food) -> Unit,
    val onDelete: (Food) -> Unit,
    val onToggleCategory: (FoodCategory) -> Unit,
    val onToggleTrait: (FoodTrait) -> Unit,
    val onManualEntry: (String) -> Unit,
    /** Cherche ce nom chez Open Food Facts, sur un tap, jamais à la frappe. */
    val onSearchRemotely: () -> Unit,
    val onClose: () -> Unit,
)
