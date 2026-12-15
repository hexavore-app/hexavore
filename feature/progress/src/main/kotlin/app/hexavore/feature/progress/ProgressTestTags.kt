package app.hexavore.feature.progress

import app.hexavore.domain.progress.Badge

/** Les nœuds que les tests désignent sans lire leur texte. */
object ProgressTestTags {
    const val GROWTH = "progress_growth"
    const val LEVEL = "progress_level"
    const val STREAK = "progress_streak"
    const val PERFECT = "progress_perfect"
    const val JOKERS = "progress_jokers"

    /** Un palier dans la vitrine : pris et récupéré. */
    fun taken(badge: Badge): String = "progress_taken_${badge.name}"

    /** Le prochain palier de sa famille. */
    fun open(badge: Badge): String = "progress_open_${badge.name}"

    /** Le bouton qui récupère la récompense d'un palier. */
    fun claim(badge: Badge): String = "progress_claim_${badge.name}"
}
