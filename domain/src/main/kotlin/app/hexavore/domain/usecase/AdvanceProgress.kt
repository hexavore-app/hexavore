package app.hexavore.domain.usecase

import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.Progress
import app.hexavore.domain.progress.ProgressStore
import app.hexavore.domain.time.Clock

/**
 * Fige ce qui vient d'être atteint, et rend les paliers qui viennent de tomber (pour la
 * célébration, qui ne se rejoue donc pas).
 *
 * Séparé de [ObserveProgress] : un flux qui écrirait en passant se relancerait lui-même.
 * Les paliers sont rangés avant les planchers, car un palier rapporte des points
 * ([Badge.reward]).
 */
class AdvanceProgress(private val store: ProgressStore, private val clock: Clock) {
    /**
     * @param progress ce que [ObserveProgress] vient de calculer.
     * @return les paliers franchis à l'instant, presque toujours aucun.
     */
    suspend operator fun invoke(progress: Progress): List<Badge> {
        val today = clock.today()
        val fallen = Badge.entries.filter { it !in progress.unlocked && progress.tally.reaches(it) }

        fallen.forEach { store.unlock(it, today) }
        store.raise(
            points = progress.points + fallen.sumOf { it.reward.toLong() },
            bestStreak = progress.tally.bestStreak,
            bestPerfectStreak = progress.tally.bestPerfectStreak,
        )
        return fallen
    }
}
