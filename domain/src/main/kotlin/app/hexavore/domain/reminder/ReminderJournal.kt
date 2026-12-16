package app.hexavore.domain.reminder

import java.time.Instant

/** Un rappel qui a sonné : quand, ce qu'il a dit, et s'il a été touché. */
data class ReminderPost(
    val reminder: Reminder,
    val at: Instant,
    val opened: Boolean = false,
    /** La phrase dite, `null` pour l'annonce de la pause. */
    val line: ReminderLine? = null,
)

/**
 * Les rappels qui ont sonné, les [KEPT] derniers de chacun : de quoi compter ceux du jour et
 * ceux qu'on ignore. Rien d'autre n'y est écrit, et rien n'en sort de l'appareil.
 */
interface ReminderJournal {
    /** Du plus ancien au plus récent. */
    suspend fun posts(): List<ReminderPost>

    suspend fun posted(reminder: Reminder, at: Instant, line: ReminderLine? = null)

    /** Le dernier de ce rappel a été touché. Sans effet s'il n'a jamais sonné. */
    suspend fun opened(reminder: Reminder)

    companion object {
        /** Assez pour compter jusqu'à la pause, qui vient au septième ignoré. */
        const val KEPT = 10
    }
}
