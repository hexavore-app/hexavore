package app.hexavore.domain.usecase

import app.hexavore.domain.ai.AiCredentials
import app.hexavore.domain.ai.activeConfiguration
import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.momentIn
import app.hexavore.domain.progress.JOURNAL_WINDOW_DAYS
import app.hexavore.domain.progress.loggingRun
import app.hexavore.domain.reminder.AgainDish
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderJournal
import app.hexavore.domain.reminder.ReminderLine
import app.hexavore.domain.reminder.ReminderMessage
import app.hexavore.domain.reminder.Ring
import app.hexavore.domain.reminder.returnAfter
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Ce que dit un rappel qui sonne : la phrase, ce qu'elle cite (série, calories restantes,
 * le plat d'hier), et ses boutons. Rien de ce qui est cité ne quitte l'appareil.
 */
class ComposeReminder(
    private val summaries: GetDaySummary,
    private val diary: DiaryRepository,
    private val credentials: AiCredentials,
    private val growth: ObserveGrowthKind,
    private val journal: ReminderJournal,
    private val clock: Clock,
    private val progress: ObserveProgress,
) {
    suspend operator fun invoke(reminder: Reminder, ring: Ring): ReminderMessage {
        val today = clock.today()
        val kind = growth().first()
        if (ring == Ring.PAUSE) return ReminderMessage(reminder, line = null, kind = kind)

        val again = reminder.moment?.let { moment ->
            diary.observeDay(today.minusDays(1)).first()
                .firstOrNull { it.momentIn(clock.zone()) == moment && it.entries.isNotEmpty() }
                ?.let { AgainDish(it.id, it.name()) }
        }
        val kcalLeft = kcalLeft(today).takeIf { reminder.moment != null }
        val absence = if (reminder == Reminder.RETURN) diary.absenceDays(today) else null
        val available = buildSet {
            add(ReminderLine.Need.NOTHING)
            if (again != null) add(ReminderLine.Need.AGAIN)
            if (kcalLeft != null) add(ReminderLine.Need.KCAL_LEFT)
            returnAfter(absence)?.let { add(it) }
        }

        return ReminderMessage(
            reminder = reminder,
            line = ReminderLine.pick(reminder, available, journal.posts()),
            kind = kind,
            streakDays = if (reminder == Reminder.STREAK) diary.streakDays(today) else 0,
            kcalLeft = kcalLeft,
            again = again,
            stage = if (reminder == Reminder.STAGE) progress().first().stage else 0,
            photo = runCatching { credentials.observe().first().activeConfiguration() != null }.getOrDefault(false),
        )
    }

    /** Ce qui reste du jour, seulement s'il reste quelque chose : un dépassement ne se dit pas ici. */
    private suspend fun kcalLeft(today: LocalDate): Int? {
        val summary = summaries(today).first()
        val goal = summary.goal ?: return null
        return (goal.kcal - summary.totals.calories.value).roundToInt().takeIf { it > 0 }
    }
}

/** Le nom écrit à la main, sinon les deux premiers aliments. */
private fun Dish.name(): String = title?.takeIf { it.isNotBlank() }
    ?: entries.take(NAMED_FOODS).joinToString(", ") { it.displayName } + if (entries.size > NAMED_FOODS) "…" else ""

private const val NAMED_FOODS = 2

/**
 * Les jours de la série qui court, sur les jours clos. Toute la fenêtre est relue : un joker
 * peut avoir gelé la veille, et ses jokers se comptent depuis le début de la série.
 */
internal suspend fun DiaryRepository.streakDays(today: LocalDate): Int {
    val from = today.minusDays(JOURNAL_WINDOW_DAYS)
    val logged = observeRange(from, today.minusDays(1)).first().map { it.date }.toSet()
    return loggingRun(logged, today = today).days
}

/**
 * Les jours sans aucun plat noté, juste avant aujourd'hui. `null` si rien n'a été noté dans la
 * fenêtre : une installation neuve n'a pas à se faire rappeler son absence.
 */
internal suspend fun DiaryRepository.absenceDays(today: LocalDate): Int? {
    val from = today.minusDays(JOURNAL_WINDOW_DAYS)
    val logged = observeRange(from, today.minusDays(1)).first().map { it.date }.toSet()
    if (logged.isEmpty()) return null
    var days = 0
    var day = today.minusDays(1)
    while (day !in logged) {
        days++
        day = day.minusDays(1)
    }
    return days
}
