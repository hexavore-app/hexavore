package app.hexavore.feature.progress

import app.hexavore.domain.progress.Badge

/** Les nœuds que les tests désignent sans lire leur texte. */
object ProgressTestTags {
    const val GROWTH = "progress_growth"

    /** Un palier pris. */
    fun taken(badge: Badge): String = "progress_taken_${badge.name}"

    /** Un palier encore à prendre. */
    fun open(badge: Badge): String = "progress_open_${badge.name}"
}
