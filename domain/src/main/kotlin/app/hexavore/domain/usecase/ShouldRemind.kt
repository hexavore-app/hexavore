package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.momentIn
import app.hexavore.domain.progress.JOURNAL_WINDOW_DAYS
import app.hexavore.domain.progress.loggingRun
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderSettings
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * Ce rappel a-t-il encore quelque chose à dire ? Décidé au moment de sonner : il se tait
 * s'il est éteint, si le repas qu'il couvre est noté (au sens de [MealMoment], comme
 * l'accueil), ou pour la série si la journée est notée ou qu'aucune série ne court.
 */
class ShouldRemind(
    private val diary: DiaryRepository,
    private val settings: ReminderSettings,
    private val clock: Clock,
) {
    suspend operator fun invoke(reminder: Reminder): Boolean {
        if (reminder !in settings.current()) return false

        val today = clock.today()
        val dishes = diary.observeDay(today).first()

        return when (val moment = reminder.moment) {
            // `momentIn`, celui que l'accueil affiche.
            null -> dishes.isEmpty() && hasStreak(today)
            else -> dishes.none { it.momentIn(clock.zone()) == moment }
        }
    }

    /**
     * Une série court-elle, sur les jours clos ? Toute la fenêtre est relue : un joker peut
     * avoir gelé la veille, et ses jokers se comptent depuis le début de la série.
     */
    private suspend fun hasStreak(today: LocalDate): Boolean {
        val from = today.minusDays(JOURNAL_WINDOW_DAYS)
        val logged = diary.observeRange(from, today.minusDays(1)).first().map { it.date }.toSet()
        return loggingRun(logged, today = today).days > 0
    }
}
