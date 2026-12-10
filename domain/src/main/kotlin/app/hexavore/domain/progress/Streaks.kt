package app.hexavore.domain.progress

import java.time.LocalDate

/**
 * Deux séries : l'une dit qu'on **note** (contre l'abandon), l'autre qu'on **tient**
 * ([PerfectDay]).
 */
data class Streaks(
    /** Jours consécutifs portant au moins un plat. */
    val logging: Int,
    /** Jours consécutifs **clos** et parfaits. */
    val perfect: Int,
) {
    companion object {
        val NONE = Streaks(logging = 0, perfect = 0)
    }
}

/**
 * La série de saisie, aujourd'hui compris s'il est noté. Une journée en cours ne casse
 * rien : le décompte part d'hier sinon.
 */
fun loggingStreak(logged: Set<LocalDate>, today: LocalDate): Int {
    val start = if (today in logged) today else today.minusDays(1)
    return runLengthBefore(logged, start)
}

/** La série parfaite, sur les jours clos seulement : la journée en cours n'est pas finie. */
fun perfectStreak(perfect: Set<LocalDate>, today: LocalDate): Int = runLengthBefore(perfect, today.minusDays(1))

/** Combien de jours consécutifs finissent en [last], celui-ci compris. */
private fun runLengthBefore(days: Set<LocalDate>, last: LocalDate): Int {
    var count = 0
    var cursor = last
    while (cursor in days) {
        count++
        cursor = cursor.minusDays(1)
    }
    return count
}
