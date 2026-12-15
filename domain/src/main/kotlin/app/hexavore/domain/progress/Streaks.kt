package app.hexavore.domain.progress

import java.time.LocalDate

/**
 * Deux séries : l'une dit qu'on **note** (contre l'abandon), l'autre qu'on **tient**
 * ([PerfectDay]).
 */
data class Streaks(
    /** Jours consécutifs portant au moins un plat ; un jour gelé la tient sans la faire monter. */
    val logging: Int,
    /** Jours consécutifs **clos** et parfaits. Un jour gelé la tient sans la faire monter. */
    val perfect: Int,
    /** Les jokers en réserve, de 0 à [Joker.MAX_HELD]. */
    val jokers: Int = 0,
    /** Les jours vides que les jokers ont gelés, dans la série en cours seulement. */
    val frozen: Set<LocalDate> = emptySet(),
    /**
     * Tous les jours qu'un joker a sauvés dans le journal relu, même d'une série cassée
     * depuis : le calendrier les marque d'un flocon.
     */
    val saved: Set<LocalDate> = emptySet(),
    /** Les sept derniers jours, du plus ancien à aujourd'hui : la semaine des deux séries. */
    val week: List<WeekDay> = emptyList(),
) {
    /** Dans combien de jours de série tombe le prochain joker ; `null` quand la réserve est pleine. */
    val daysToNextJoker: Int?
        get() = if (jokers >= Joker.MAX_HELD) null else Joker.EARNED_EVERY - logging % Joker.EARNED_EVERY

    companion object {
        val NONE = Streaks(logging = 0, perfect = 0)

        /** Combien de jours montre la semaine. */
        const val WEEK_DAYS: Long = 7
    }
}

/**
 * Un jour de la semaine des séries. [perfect] ne vaut que pour un jour clos ; [frozen] : un
 * joker l'a sauvé.
 */
data class WeekDay(val date: LocalDate, val logged: Boolean, val perfect: Boolean, val frozen: Boolean)

/**
 * Ce que la progression relit du journal : un peu plus d'un an, pour constater le palier
 * des 365 jours et rejouer les jokers d'une série sur le journal seul.
 */
internal const val JOURNAL_WINDOW_DAYS: Long = 400L

/** Le joker de série : des choix d'auteur, en constantes. */
object Joker {
    /** Un joker gagné par tranche de tant de jours notés dans la série. */
    const val EARNED_EVERY: Int = 7

    /** Pas plus en réserve. */
    const val MAX_HELD: Int = 2
}

/**
 * La série de saisie, ses jokers en réserve et les jours qu'ils ont gelés. [broken] : la
 * série a cassé au moins une fois depuis le premier jour noté du journal relu.
 */
data class LoggingRun(
    val days: Int,
    val jokers: Int,
    val frozen: Set<LocalDate>,
    val broken: Boolean = false,
    /** Les jours gelés de toutes les séries, la cassée comprise. */
    val saved: Set<LocalDate> = frozen,
)

/**
 * Rejoue le journal jour par jour, du premier jour noté à aujourd'hui. Un jour clos et vide
 * prend un joker s'il en reste (gelé : la série tient sans monter), sinon la série casse.
 * Aujourd'hui compte s'il est noté, et ne casse rien sinon : la journée n'est pas finie.
 *
 * Tout se déduit du journal : rattraper un jour gelé rend son joker.
 */
fun loggingRun(logged: Set<LocalDate>, today: LocalDate): LoggingRun {
    var days = 0
    var jokers = 0
    var broken = false
    val frozen = mutableSetOf<LocalDate>()
    val saved = mutableSetOf<LocalDate>()

    fun countLogged() {
        days++
        if (days % Joker.EARNED_EVERY == 0) jokers = minOf(jokers + 1, Joker.MAX_HELD)
    }

    var day = logged.filter { it < today }.minOrNull() ?: today
    while (day < today) {
        when {
            day in logged -> countLogged()
            jokers > 0 -> {
                jokers--
                frozen += day
                saved += day
            }
            else -> {
                // Sans joker, la série casse ; elle n'en avait donc plus aucun.
                days = 0
                frozen.clear()
                broken = true
            }
        }
        day = day.plusDays(1)
    }
    if (today in logged) countLogged()
    return LoggingRun(days, jokers, frozen, broken, saved)
}

/**
 * La série parfaite, sur les jours clos seulement : la journée en cours n'est pas finie. Un
 * jour [frozen] ne la casse pas et ne la fait pas monter.
 */
fun perfectStreak(perfect: Set<LocalDate>, today: LocalDate, frozen: Set<LocalDate> = emptySet()): Int {
    var count = 0
    var cursor = today.minusDays(1)
    while (cursor in perfect || cursor in frozen) {
        if (cursor in perfect) count++
        cursor = cursor.minusDays(1)
    }
    return count
}
