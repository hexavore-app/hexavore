package app.hexavore.feature.home

import app.hexavore.domain.diary.DishId
import app.hexavore.domain.nutrition.Macro

/**
 * Les nœuds que les tests désignent sans lire leur texte. L'application les expose comme
 * identifiants de ressource, que UiAutomator voit aussi.
 */
object HomeTestTags {
    /** Le grand chiffre des kcal qui restent, ou du dépassement. */
    const val REMAINING = "home_remaining"

    /** La puce de retour à aujourd'hui : son libellé est aussi le titre du jour courant. */
    const val BACK_TO_TODAY = "home_back_to_today"

    // Les états d'une journée.
    const val NO_GOAL = "home_no_goal"
    const val SET_UP_GOAL = "home_set_up_goal"
    const val BEFORE_FIRST_GOAL = "home_before_first_goal"
    const val UNREADABLE_DAY = "home_unreadable_day"
    const val RETRY = "home_retry"
    const val EMPTY_DAY = "home_empty_day"
    const val EMPTY_PAST_DAY = "home_empty_past_day"

    /** La barre d'une macro sous l'hexagone, qui ouvre ses sources. */
    fun macroBar(macro: Macro): String = "home_macro_bar_${macro.name.lowercase()}"

    // L'en-tête.
    const val LEVEL = "home_level"
    const val OPEN_WEIGHT = "home_open_weight"
    const val OPEN_SETTINGS = "home_open_settings"

    // La barre du bas et son menu.
    const val SHOOT = "home_shoot"
    const val MORE = "home_more"
    const val ADD_SCAN = "home_add_scan"
    const val ADD_BY_HAND = "home_add_by_hand"
    const val ADD_FAVORITES = "home_add_favorites"
    const val AI_CONFIGURE = "home_ai_configure"

    /** La carte d'un plat de la journée. */
    fun dish(id: DishId): String = "home_dish_${id.value}"
}
