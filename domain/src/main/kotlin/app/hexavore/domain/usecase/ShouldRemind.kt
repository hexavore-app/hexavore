package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.momentIn
import app.hexavore.domain.profile.WeightLog
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderJournal
import app.hexavore.domain.reminder.ReminderPacing
import app.hexavore.domain.reminder.ReminderPlan
import app.hexavore.domain.reminder.ReminderPost
import app.hexavore.domain.reminder.Ring
import app.hexavore.domain.reminder.returnAfter
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * Ce que fait un rappel à son heure, décidé au moment de sonner. Il se tait s'il est
 * éteint, s'il n'a rien à dire (le repas est noté, au sens de [momentIn] comme l'accueil ;
 * pour la série, la journée est notée ou aucune série ne court ; pour la pesée, la dernière
 * date d'une semaine ; pour le retour, le troisième ou le septième jour sans repas noté),
 * si les limites du jour l'interdisent, ou si un rappel prioritaire sonne dans les trois
 * heures. Puis il se fait plus rare à mesure qu'on l'ignore ([ReminderPacing]).
 */
class ShouldRemind(
    private val diary: DiaryRepository,
    private val weights: WeightLog,
    private val plans: PlanReminders,
    private val journal: ReminderJournal,
    private val clock: Clock,
    private val progress: ProgressReminders,
) {
    suspend operator fun invoke(reminder: Reminder): Ring {
        val plan = plans.current()
        val today = clock.today()
        val now = clock.now()
        val dishes = diary.observeDay(today).first()
        val posts = journal.posts()

        val silent = reminder !in plan.setup ||
            !hasSomethingToSay(reminder, dishes, today, posts) ||
            !ReminderPacing.allows(posts, now.atZone(clock.zone()), fixed = plan.isFixed(reminder)) ||
            yieldsToHigher(reminder, plan, dishes, today, now, posts)
        if (silent) return Ring.SILENT

        val own = posts.filter { it.reminder == reminder }
        val answers = own.firstOrNull()?.let { answers(reminder, since = it.at) }.orEmpty()
        return ReminderPacing.paced(
            run = ReminderPacing.ignoredRun(own, answers, now),
            lastPosted = own.lastOrNull()?.at?.atZone(clock.zone())?.toLocalDate(),
            today = today,
        )
    }

    private suspend fun hasSomethingToSay(
        reminder: Reminder,
        dishes: List<Dish>,
        today: LocalDate,
        posts: List<ReminderPost>,
    ): Boolean = when (reminder) {
        Reminder.BREAKFAST, Reminder.LUNCH, Reminder.DINNER ->
            dishes.none { it.momentIn(clock.zone()) == reminder.moment }
        Reminder.STREAK -> dishes.isEmpty() && diary.streakDays(today) > 0
        Reminder.WEIGHING -> weighingDue(today, posts)
        Reminder.RETURN -> dishes.isEmpty() && returnAfter(diary.absenceDays(today)) != null
        Reminder.STAGE, Reminder.ADJUSTMENT -> progress.hasSomethingToSay(reminder, posts, today)

        // Une série cassée se rappelle tant que rien n'est noté ce jour-là.
        Reminder.FADING -> dishes.isEmpty() && progress.hasSomethingToSay(reminder, posts, today)
    }

    /**
     * Une pesée est due une semaine après la dernière, à condition d'avoir déjà pesé. Une seule
     * demande par pesée : ignorée, elle ne revient qu'après une nouvelle pesée.
     */
    private suspend fun weighingDue(today: LocalDate, posts: List<ReminderPost>): Boolean {
        val last = weights.observeLatest().first()
        if (last == null || last.date > today.minusDays(WEIGHING_EVERY_DAYS)) return false
        val since = last.date.atStartOfDay(clock.zone()).toInstant()
        return posts.none { it.reminder == Reminder.WEIGHING && !it.at.isBefore(since) }
    }

    /**
     * Un rappel prioritaire allumé, qui sonnera dans les trois heures et qui aurait de quoi
     * dire : celui-ci lui laisse la place (le dîner s'efface devant la série un soir vide).
     */
    private suspend fun yieldsToHigher(
        reminder: Reminder,
        plan: ReminderPlan,
        dishes: List<Dish>,
        today: LocalDate,
        now: Instant,
        posts: List<ReminderPost>,
    ): Boolean = plan.setup.enabled
        .filter { it.channel < reminder.channel }
        .any { higher ->
            val at = today.atTime(plan[higher]).atZone(clock.zone()).toInstant()
            at.isAfter(now) &&
                !at.isAfter(now.plus(ReminderPacing.SPACING)) &&
                hasSomethingToSay(higher, dishes, today, posts)
        }

    /**
     * Les heures où l'on a répondu à ce rappel, depuis [since]. Une pesée répond quand elle est
     * faite ce jour-là, sans heure connue : on la compte à la fin de la journée.
     */
    private suspend fun answers(reminder: Reminder, since: Instant): List<Instant> {
        if (reminder == Reminder.WEIGHING) {
            return weights.observeHistory().first()
                .map { it.date.atTime(LocalTime.MAX).atZone(clock.zone()).toInstant() }
                .filter { !it.isBefore(since) }
        }
        val from = since.atZone(clock.zone()).toLocalDate()
        return diary.observeRange(from, clock.today()).first()
            .filter { dish -> reminder.moment.let { it == null || dish.momentIn(clock.zone()) == it } }
            .map { it.loggedAt }
    }
}

/** Une pesée se redemande une semaine après la dernière. */
private const val WEIGHING_EVERY_DAYS = 7L
