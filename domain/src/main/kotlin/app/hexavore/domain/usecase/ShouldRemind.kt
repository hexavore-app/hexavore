package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.momentIn
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderJournal
import app.hexavore.domain.reminder.ReminderPacing
import app.hexavore.domain.reminder.ReminderPlan
import app.hexavore.domain.reminder.Ring
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate

/**
 * Ce que fait un rappel à son heure, décidé au moment de sonner. Il se tait s'il est
 * éteint, s'il n'a rien à dire (le repas est noté, au sens de [momentIn] comme l'accueil ;
 * pour la série, la journée est notée ou aucune série ne court), si les limites du jour
 * l'interdisent, ou si un rappel prioritaire sonne dans les trois heures. Puis il se fait
 * plus rare à mesure qu'on l'ignore ([ReminderPacing]).
 */
class ShouldRemind(
    private val diary: DiaryRepository,
    private val plans: PlanReminders,
    private val journal: ReminderJournal,
    private val clock: Clock,
) {
    suspend operator fun invoke(reminder: Reminder): Ring {
        val plan = plans.current()
        val today = clock.today()
        val now = clock.now()
        val dishes = diary.observeDay(today).first()
        val posts = journal.posts()

        val silent = reminder !in plan.setup ||
            !hasSomethingToSay(reminder, dishes, today) ||
            !ReminderPacing.allows(posts, now.atZone(clock.zone()), fixed = plan.isFixed(reminder)) ||
            yieldsToHigher(reminder, plan, dishes, today, now)
        if (silent) return Ring.SILENT

        val own = posts.filter { it.reminder == reminder }
        val answers = own.firstOrNull()?.let { answers(reminder, since = it.at) }.orEmpty()
        return ReminderPacing.paced(
            run = ReminderPacing.ignoredRun(own, answers, now),
            lastPosted = own.lastOrNull()?.at?.atZone(clock.zone())?.toLocalDate(),
            today = today,
        )
    }

    private suspend fun hasSomethingToSay(reminder: Reminder, dishes: List<Dish>, today: LocalDate): Boolean =
        when (val moment = reminder.moment) {
            null -> dishes.isEmpty() && diary.streakDays(today) > 0
            else -> dishes.none { it.momentIn(clock.zone()) == moment }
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
    ): Boolean = plan.setup.enabled
        .filter { it.channel < reminder.channel }
        .any { higher ->
            val at = today.atTime(plan[higher]).atZone(clock.zone()).toInstant()
            at.isAfter(now) &&
                !at.isAfter(now.plus(ReminderPacing.SPACING)) &&
                hasSomethingToSay(higher, dishes, today)
        }

    /** Les heures où l'on a noté ce que ce rappel couvre, depuis [since]. */
    private suspend fun answers(reminder: Reminder, since: Instant): List<Instant> {
        val from = since.atZone(clock.zone()).toLocalDate()
        return diary.observeRange(from, clock.today()).first()
            .filter { dish -> reminder.moment.let { it == null || dish.momentIn(clock.zone()) == it } }
            .map { it.loggedAt }
    }
}
