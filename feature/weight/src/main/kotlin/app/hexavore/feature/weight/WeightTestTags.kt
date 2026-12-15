package app.hexavore.feature.weight

import java.time.LocalDate

/** Les nœuds que les tests désignent sans lire leur texte. */
object WeightTestTags {
    const val ADD = "weight_add"
    const val EMPTY = "weight_empty"
    const val UNREADABLE = "weight_unreadable"
    const val CURVE_MISSING = "weight_curve_missing"
    const val DELETE = "weight_delete"
    const val FIELD = "weight_field"
    const val TREND = "weight_trend"
    const val CONFIRM = "weight_confirm"
    const val CANCEL = "weight_cancel"
    const val SCRUB_BUBBLE = "weight_scrub_bubble"

    /** La ligne d'une pesée. */
    fun weighing(date: LocalDate): String = "weight_weighing_$date"

    /** Le point d'une pesée sur la courbe. */
    fun point(date: LocalDate): String = "weight_point_$date"
}
