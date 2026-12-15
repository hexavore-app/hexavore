package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.Goals
import app.hexavore.domain.goal.activeOn
import app.hexavore.domain.nutrition.MacroTotals
import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.JOURNAL_WINDOW_DAYS
import app.hexavore.domain.progress.Level
import app.hexavore.domain.progress.PerfectDay
import app.hexavore.domain.progress.Points
import app.hexavore.domain.progress.Progress
import app.hexavore.domain.progress.ProgressStore
import app.hexavore.domain.progress.StoredProgress
import app.hexavore.domain.progress.Streaks
import app.hexavore.domain.progress.Tally
import app.hexavore.domain.progress.Vitality
import app.hexavore.domain.progress.WeekDay
import app.hexavore.domain.progress.loggingRun
import app.hexavore.domain.progress.perfectStreak
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/**
 * Où en est la progression, à cet instant.
 *
 * Séries, points et compte des plats se recalculent depuis le journal à chaque changement :
 * noter un plat fait monter les points dans la seconde. Ce que le journal ne peut redire
 * (paliers pris, meilleurs scores) vient de [ProgressStore], et la lecture garde le plus
 * grand des deux. Le journal n'est relu que sur [JOURNAL_WINDOW_DAYS] jours ; au-delà, le plancher
 * rangé prend le relais. Les plats d'exemple du tour guidé ne comptent pas : ce qui se
 * range ne se reprend pas.
 */
class ObserveProgress(
    private val diary: DiaryRepository,
    private val goals: Goals,
    private val store: ProgressStore,
    private val clock: Clock,
) {
    operator fun invoke(): Flow<Progress> {
        val today = clock.today()
        return combine(
            diary.observeRange(today.minusDays(JOURNAL_WINDOW_DAYS), today).map { it.filterNot(Dish::isTourSample) },
            goals.observeAll(),
            store.observe(),
        ) { dishes, allGoals, stored ->
            progressOf(dishes, allGoals, stored, today)
        }
    }

    private fun progressOf(
        dishes: List<Dish>,
        allGoals: List<Goal>,
        stored: StoredProgress,
        today: LocalDate,
    ): Progress {
        val byDay = dishes.groupBy { it.date }
        val logged = byDay.keys
        val perfect = byDay.filterKeys { it.isBefore(today) }.filterValues { isPerfect(it, allGoals) }.keys

        val run = loggingRun(logged, today)
        val streaks = Streaks(
            logging = run.days,
            perfect = perfectStreak(perfect, today, run.frozen),
            jokers = run.jokers,
            frozen = run.frozen,
            saved = run.saved,
            week = (Streaks.WEEK_DAYS - 1 downTo 0).map { back ->
                val day = today.minusDays(back)
                WeekDay(day, logged = day in logged, perfect = day in perfect, frozen = day in run.saved)
            },
        )
        // Le plus grand des deux, partout.
        val tally = Tally(
            bestStreak = maxOf(streaks.logging, stored.bestStreak),
            dishes = dishes.size,
            bestPerfectStreak = maxOf(streaks.perfect, stored.bestPerfectStreak),
            discovered = discoveries(dishes) + stored.unlocked.keys,
        )
        // Seuls les paliers recuperes rapportent.
        val claimed = stored.unlocked.keys - stored.unclaimed
        val points = maxOf(pointsOf(dishes, logged, perfect, today, claimed), stored.points)

        return Progress(
            points = points,
            level = Level.of(points),
            streaks = streaks,
            tally = tally,
            unlocked = stored.unlocked,
            claimable = stored.unclaimed intersect stored.unlocked.keys,
            next = nextBadge(tally, stored.unlocked.keys),
            vitality = Vitality.of(run),
        )
    }

    /**
     * Une journée close est-elle restée dans sa fourchette, selon l'objectif et la
     * stratégie de ce jour-là ?
     */
    private fun isPerfect(ofDay: List<Dish>, allGoals: List<Goal>): Boolean {
        val goal = allGoals.activeOn(ofDay.first().date) ?: return false
        val totals = MacroTotals.of(ofDay.flatMap { it.entries }.map { it.macros })
        return PerfectDay.of(totals, goal.daily, goal.strategy)
    }

    /**
     * Ce que le journal vaut en points. Le jour en cours compte ses plats mais pas sa
     * journée, qui n'est pas close. Au-delà de [Points.DISHES_PER_DAY] plats, un jour ne
     * rapporte plus rien de ses plats.
     */
    private fun pointsOf(
        dishes: List<Dish>,
        logged: Set<LocalDate>,
        perfect: Set<LocalDate>,
        today: LocalDate,
        claimed: Set<Badge>,
    ): Long {
        val closedDays = logged.count { it.isBefore(today) }
        val paidDishes = dishes.groupingBy { it.date }.eachCount().values.sumOf { minOf(it, Points.DISHES_PER_DAY) }
        return paidDishes.toLong() * Points.PER_DISH +
            closedDays.toLong() * Points.PER_LOGGED_DAY +
            perfect.size.toLong() * Points.PER_PERFECT_DAY +
            claimed.sumOf { it.reward.toLong() }
    }

    /**
     * Les modes de saisie déjà essayés, lus dans les plats. Un favori se reconnaît à son
     * lien : c'est l'avoir **enregistré** qui compte.
     */
    private fun discoveries(dishes: List<Dish>): Set<Badge> = buildSet {
        if (dishes.any { it.source == EntrySource.BARCODE }) add(Badge.FIRST_SCAN)
        if (dishes.any { it.source == EntrySource.PHOTO_AI }) add(Badge.FIRST_PHOTO)
        if (dishes.any { it.source == EntrySource.TEXT_AI }) add(Badge.FIRST_TEXT)
        if (dishes.any { it.favoriteId != null }) add(Badge.FIRST_FAVORITE)
    }

    /**
     * Le prochain palier : celui dont il manque le moins, rapporté à son seuil. Sans la
     * découverte, qui n'est pas un objectif et coûterait une dépense d'IA.
     */
    private fun nextBadge(tally: Tally, unlocked: Set<Badge>): Badge? = Badge.entries
        .filter { it !in unlocked && it.family != Badge.Family.DISCOVERY }
        .minByOrNull { badge ->
            val done = when (badge.family) {
                Badge.Family.STREAK -> tally.bestStreak
                Badge.Family.VOLUME -> tally.dishes
                Badge.Family.PERFECT -> tally.bestPerfectStreak
                Badge.Family.DISCOVERY -> 0
            }
            (badge.threshold - done).coerceAtLeast(0).toDouble() / badge.threshold
        }
}
