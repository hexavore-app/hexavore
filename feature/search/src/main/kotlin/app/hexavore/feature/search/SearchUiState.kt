package app.hexavore.feature.search

import androidx.compose.runtime.Immutable
import app.hexavore.domain.food.Food

/** Ce que l'écran de recherche montre, un état par variante. */
@Immutable
internal sealed interface SearchUiState {
    /** Avant toute frappe : les récents et les épinglés. */
    data class Shortcuts(val recent: List<Food>, val favorites: List<Food>) : SearchUiState

    /**
     * La requête est partie. Distinct de [Results] vide : « aucun résultat » ne clignote
     * pas à chaque frappe.
     */
    data object Searching : SearchUiState

    data class Results(val query: String, val foods: List<Food>) : SearchUiState

    /** Rien ne correspond. La requête nomme le bouton de création. */
    data class Empty(val query: String) : SearchUiState

    /** La lecture a échoué. Sans détail : une base illisible appelle le même geste. */
    data object Error : SearchUiState
}
