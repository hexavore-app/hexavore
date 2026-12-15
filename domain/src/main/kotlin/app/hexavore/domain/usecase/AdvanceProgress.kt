package app.hexavore.domain.usecase

import app.hexavore.domain.progress.Achievement
import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.Progress
import app.hexavore.domain.progress.ProgressStore
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.first

/**
 * Fige ce qui vient d'être atteint, et rend le niveau qui vient de passer (pour la
 * célébration, qui ne se rejoue donc pas). Le niveau monté se lit contre
 * les points rangés au relevé précédent ; ils ne descendent jamais, un plat supprimé puis
 * remis ne refait pas monter.
 *
 * Séparé de [ObserveProgress] : un flux qui écrirait en passant se relancerait lui-même.
 * Un palier qui tombe est rangé sans ses points : ils attendent [ClaimBadge].
 */
class AdvanceProgress(private val store: ProgressStore, private val clock: Clock) {
    /**
     * @param progress ce que [ObserveProgress] vient de calculer.
     * @return le niveau franchi à l'instant, presque toujours `null`.
     */
    suspend operator fun invoke(progress: Progress): Achievement.LevelReached? {
        val today = clock.today()
        val before = store.observe().first().points

        Badge.entries
            .filter { it !in progress.unlocked && progress.tally.reaches(it) }
            .forEach { store.unlock(it, today) }
        store.raise(
            points = progress.points,
            bestStreak = progress.tally.bestStreak,
            bestPerfectStreak = progress.tally.bestPerfectStreak,
        )
        return Achievement.LevelReached.between(before, progress.points)
    }
}

/**
 * Récupère les points d'un palier débloqué. Le plancher monte **avant** que le palier
 * change d'état : le relevé qui suit voit déjà les points rangés, et l'accueil ne fête pas
 * une seconde fois le niveau passé ici.
 */
class ClaimBadge(private val store: ProgressStore) {
    /**
     * @param progress ce que montre l'écran où l'on récupère.
     * @return le niveau que ces points font passer, ou `null`.
     */
    suspend operator fun invoke(progress: Progress, badge: Badge): Achievement.LevelReached? {
        if (badge !in progress.claimable) return null
        val before = maxOf(progress.points, store.observe().first().points)
        val after = before + badge.reward
        store.raise(after, progress.tally.bestStreak, progress.tally.bestPerfectStreak)
        store.claim(badge)
        return Achievement.LevelReached.between(before, after)
    }
}
