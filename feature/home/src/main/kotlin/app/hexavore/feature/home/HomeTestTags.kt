package app.hexavore.feature.home

/**
 * Les nœuds que les tests désignent sans lire leur texte. L'application les expose comme
 * identifiants de ressource, que UiAutomator voit aussi.
 */
object HomeTestTags {
    /** Le grand chiffre des kcal qui restent, ou du dépassement. */
    const val REMAINING = "home_remaining"

    /** La puce de retour à aujourd'hui : son libellé est aussi le titre du jour courant. */
    const val BACK_TO_TODAY = "home_back_to_today"
}
