package app.hexavore.domain.usecase

import app.hexavore.domain.goal.Goals
import app.hexavore.domain.profile.WeightAim
import app.hexavore.domain.profile.WeightEntry
import app.hexavore.domain.profile.WeightLog
import app.hexavore.domain.profile.declaredAim
import app.hexavore.domain.profile.trendByDate
import app.hexavore.domain.profile.weeklySlopeOn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

/**
 * La courbe de poids : les pesées brutes, discrètes, sous une tendance qui porte
 * l'information, et le cap annoncé.
 */
class GetWeightTrend(private val weights: WeightLog, private val goals: Goals) {
    operator fun invoke(): Flow<WeightTrend> = combine(weights.observeHistory(), goals.observeCurrent()) { log, goal ->
        val trends = log.trendByDate()
        WeightTrend(
            points = log.map { TrendPoint(it.date, it.weightKg, trends.getValue(it.date)) },
            aim = goal?.declaredAim(log),
        )
    }
}

/** Une pesée et la tendance au même jour, qui existe dès la première pesée. */
data class TrendPoint(val date: LocalDate, val weightKg: Double, val trendKg: Double)

/** La courbe entière. [points] est vide avant la première pesée. */
data class WeightTrend(val points: List<TrendPoint>, val aim: WeightAim? = null) {
    /** La dernière pesée connue, celle que l'écran affiche en grand. */
    val latest: WeightEntry?
        get() = points.lastOrNull()?.let { WeightEntry(it.date, it.weightKg) }

    /**
     * La pente réelle en kg par semaine, `null` tant que les deux fenêtres sont trop
     * pauvres.
     */
    fun weeklySlopeOn(day: LocalDate): Double? = points.map { WeightEntry(it.date, it.weightKg) }.weeklySlopeOn(day)
}
