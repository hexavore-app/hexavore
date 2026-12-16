package app.hexavore.domain.reminder

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** Ce qu'un rappel fait à son heure. */
enum class Ring {
    SILENT,
    REMIND,

    /** Il annonce, une fois, qu'il se tait jusqu'au prochain repas noté. */
    PAUSE,
}

/**
 * Les règles communes à tous les rappels : peu, espacés, jamais la nuit, et de moins en moins
 * quand on les ignore. Un rappel ignoré n'a pas été touché, et son repas n'a pas été noté
 * dans les [ANSWER_WINDOW] qui suivent.
 */
object ReminderPacing {
    const val PER_DAY = 3
    val SPACING: Duration = Duration.ofHours(3)
    val ANSWER_WINDOW: Duration = Duration.ofHours(2)

    /** Ignoré tant de fois de suite : un jour sur deux. */
    const val SPARSE_AFTER = 3

    /** Ignoré tant de fois de suite : la pause est dite, puis plus rien. */
    const val PAUSE_AFTER = 7

    private val QUIET_FROM: LocalTime = LocalTime.of(22, 0)
    private val QUIET_UNTIL: LocalTime = LocalTime.of(8, 0)

    /** La dernière heure qu'on apprend : plus tard, on approcherait du silence de la nuit. */
    val LATEST: LocalTime = LocalTime.of(21, 45)
    val EARLIEST: LocalTime = QUIET_UNTIL

    /**
     * Combien de fois de suite ce rappel a été ignoré depuis la dernière réponse (un plat
     * qu'il couvre, ou le rappel touché). [own] : ce rappel seul, du plus ancien au plus récent.
     */
    fun ignoredRun(own: List<ReminderPost>, answers: List<Instant>, now: Instant): Int {
        val answered = (answers + own.filter { it.opened }.map { it.at }).maxOrNull() ?: Instant.MIN
        return own.count { !it.opened && it.at.isAfter(answered) && !it.at.plus(ANSWER_WINDOW).isAfter(now) }
    }

    /** Tous les jours, puis un jour sur deux, puis la pause dite une fois, puis rien. */
    fun paced(run: Int, lastPosted: LocalDate?, today: LocalDate): Ring = when {
        run < SPARSE_AFTER -> Ring.REMIND
        run > PAUSE_AFTER -> Ring.SILENT
        lastPosted != null && !lastPosted.isBefore(today.minusDays(1)) -> Ring.SILENT
        run == PAUSE_AFTER -> Ring.PAUSE
        else -> Ring.REMIND
    }

    /**
     * Trois par jour au plus, trois heures d'écart, rien entre 22 h et 8 h, sauf pour une
     * heure réglée à la main ([fixed]). [posts] : tous les rappels.
     */
    fun allows(posts: List<ReminderPost>, now: ZonedDateTime, fixed: Boolean): Boolean {
        val time = now.toLocalTime()
        val quiet = !time.isBefore(QUIET_FROM) || time.isBefore(QUIET_UNTIL)
        if (quiet && !fixed) return false

        val today = now.toLocalDate()
        val instant = now.toInstant()
        val sameDay = posts.count { it.at.atZone(now.zone).toLocalDate() == today }
        val tooClose = posts.any { it.at.isAfter(instant.minus(SPACING)) }
        return sameDay < PER_DAY && !tooClose
    }
}
