package app.hexavore.feature.search

import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.food.FoodId

/** Les nœuds que les tests désignent sans lire leur texte. */
object SearchTestTags {
    const val QUERY = "search_query"
    const val MANUAL_ENTRY = "search_manual_entry"
    const val REMOTE = "search_remote"

    // Les états de la liste.
    const val FIRST_TIME = "search_first_time"
    const val SEARCHING = "search_searching"
    const val NO_RESULT = "search_no_result"
    const val READ_FAILED = "search_read_failed"
    const val CLOSE = "search_close"

    // L'aliment personnel.
    const val CUSTOM_NAME = "custom_name"
    const val CUSTOM_SAVE = "custom_save"
    const val CUSTOM_CANCEL = "custom_cancel"
    const val CUSTOM_INCOMPLETE = "custom_incomplete"
    const val CUSTOM_WRITE_FAILED = "custom_write_failed"
    const val CUSTOM_RETRY = "custom_retry"
    const val CONTRIBUTE = "custom_contribute"
    const val DECLINE = "custom_decline"

    // Les favoris.
    const val FAVORITES_QUERY = "favorites_query"
    const val FAVORITES_CLOSE = "favorites_close"
    const val FAVORITES_ERROR = "favorites_error"
    const val FAVORITES_EMPTY = "favorites_empty"
    const val FAVORITES_NONE_MATCHING = "favorites_none_matching"
    const val FAVORITE_EDIT = "favorite_edit"
    const val FAVORITE_DELETE = "favorite_delete"

    fun favorite(id: FavoriteDishId): String = "favorite_${id.value}"

    /** La ligne d'un aliment, son épingle et sa corbeille. */
    fun food(id: FoodId): String = "search_food_${id.value}"

    fun pin(id: FoodId): String = "search_pin_${id.value}"

    fun delete(id: FoodId): String = "search_delete_${id.value}"
}
