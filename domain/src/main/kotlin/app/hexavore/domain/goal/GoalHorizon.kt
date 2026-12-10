package app.hexavore.domain.goal

import java.time.LocalDate

/**
 * Les échéances proposées, en mois : trois pastilles plutôt qu'un calendrier, car c'est le
 * rythme qui compte. La date atteignable de [GoalSafetyPolicy] s'y ajoute quand l'échéance
 * est intenable. Ici car deux écrans les proposent.
 */
enum class GoalHorizon(val months: Long) {
    THREE_MONTHS(THREE),
    SIX_MONTHS(SIX),
    TWELVE_MONTHS(TWELVE),
    ;

    fun dateFrom(today: LocalDate): LocalDate = today.plusMonths(months)

    companion object {
        /** L'horizon que porte une date, s'il correspond exactement à l'une des trois. */
        fun of(today: LocalDate, date: LocalDate?): GoalHorizon? =
            date?.let { chosen -> entries.firstOrNull { it.dateFrom(today) == chosen } }
    }
}

private const val THREE = 3L
private const val SIX = 6L
private const val TWELVE = 12L
