package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.progress.JOURNAL_WINDOW_DAYS
import app.hexavore.domain.progress.Vitality
import app.hexavore.domain.progress.loggingRun
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderAnnouncements
import app.hexavore.domain.reminder.ReminderPost
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Ce que les rappels de progression ont à dire : une étape franchie, une série cassée, une
 * suggestion d'ajustement prête. Chacun ne sonne qu'une fois pour ce qu'il annonce : l'étape
 * et la suggestion sont notées au moment de l'envoi, la cassure se lit dans les rappels déjà posés.
 */
class ProgressReminders(
    private val observeProgress: ObserveProgress,
    private val suggestions: SuggestGoalAdjustment,
    private val diary: DiaryRepository,
    private val announcements: ReminderAnnouncements,
    private val clock: Clock,
) {
    /**
     * Au premier lancement après la mise à jour, l'étape où l'on se trouve déjà est vue : elle
     * ne s'annonce pas. Sans cette base, un compte ancien recevrait une annonce pour une étape
     * franchie avant la mise à jour.
     */
    suspend fun settleBaseline() {
        if (announcements.announcedStage() == null) announcements.announceStage(currentStage())
    }

    suspend fun hasSomethingToSay(reminder: Reminder, posts: List<ReminderPost>, today: LocalDate): Boolean =
        when (reminder) {
            Reminder.STAGE -> stageToAnnounce()
            Reminder.FADING -> fadingToSay(posts, today)
            Reminder.ADJUSTMENT -> adjustmentToAnnounce()
            Reminder.BREAKFAST, Reminder.LUNCH, Reminder.DINNER, Reminder.STREAK, Reminder.WEIGHING, Reminder.RETURN ->
                error("$reminder n'est pas un rappel de progression")
        }

    /** À appeler une fois le rappel posté : l'étape ou la suggestion ne sonneront plus. */
    suspend fun announced(reminder: Reminder) {
        when (reminder) {
            Reminder.STAGE -> announcements.announceStage(currentStage())
            Reminder.ADJUSTMENT -> suggestedKcal()?.let { announcements.announceAdjustment(it) }
            Reminder.FADING,
            Reminder.BREAKFAST, Reminder.LUNCH, Reminder.DINNER, Reminder.STREAK, Reminder.WEIGHING, Reminder.RETURN,
            -> Unit
        }
    }

    private suspend fun currentStage(): Int = observeProgress().first().stage

    /** Une étape au-dessus de la dernière annoncée. Sans base posée, rien. */
    private suspend fun stageToAnnounce(): Boolean {
        val announced = announcements.announcedStage() ?: return false
        return currentStage() > announced
    }

    /**
     * La série est cassée (plus rien à reprendre) et la dernière annonce date d'après le dernier
     * repas noté : une fois par cassure. Le repas d'aujourd'hui se lit dans [hasSomethingToSay]
     * de [ShouldRemind], pas ici.
     */
    private suspend fun fadingToSay(posts: List<ReminderPost>, today: LocalDate): Boolean {
        val logged = diary.observeRange(today.minusDays(JOURNAL_WINDOW_DAYS), today.minusDays(1))
            .first().map { it.date }.toSet()
        val lastLogged = logged.maxOrNull()
        return lastLogged != null &&
            Vitality.of(loggingRun(logged, today)) == Vitality.WILTED &&
            posts.none { post ->
                post.reminder == Reminder.FADING &&
                    !post.at.isBefore(lastLogged.plusDays(1).atStartOfDay(clock.zone()).toInstant())
            }
    }

    private suspend fun adjustmentToAnnounce(): Boolean {
        val kcal = suggestedKcal() ?: return false
        return announcements.announcedAdjustment() != kcal
    }

    private suspend fun suggestedKcal(): Int? = suggestions().first()?.proposed?.kcal?.roundToInt()
}
