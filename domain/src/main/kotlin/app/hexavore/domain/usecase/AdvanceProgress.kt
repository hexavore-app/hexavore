package app.hexavore.domain.usecase

import app.hexavore.domain.progress.Achievement
import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.Growth
import app.hexavore.domain.progress.Level
import app.hexavore.domain.progress.Progress
import app.hexavore.domain.progress.ProgressStore
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.first

/**
 * Fige ce qui vient d'être atteint, et rend ce qui vient de tomber (pour la célébration,
 * qui ne se rejoue donc pas) : les paliers, puis le niveau. Le niveau monté se lit contre
 * les points rangés au relevé précédent ; ils ne descendent jamais, un plat supprimé puis
 * remis ne refait pas monter.
 *
 * Séparé de [ObserveProgress] : un flux qui écrirait en passant se relancerait lui-même.
 * Les paliers sont rangés avant les planchers, car un palier rapporte des points
 * ([Badge.reward]).
 */
class AdvanceProgress(private val store: ProgressStore, private val clock: Clock) {
    /**
     * @param progress ce que [ObserveProgress] vient de calculer.
     * @return ce qui est franchi à l'instant, presque toujours rien.
     */
    suspend operator fun invoke(progress: Progress): List<Achievement> {
        val today = clock.today()
        val fallen = Badge.entries.filter { it !in progress.unlocked && progress.tally.reaches(it) }
        val before = Level.of(store.observe().first().points)
        val points = progress.points + fallen.sumOf { it.reward.toLong() }

        fallen.forEach { store.unlock(it, today) }
        store.raise(
            points = points,
            bestStreak = progress.tally.bestStreak,
            bestPerfectStreak = progress.tally.bestPerfectStreak,
        )
        return fallen.map(Achievement::BadgeUnlocked) + listOfNotNull(levelReached(before, Level.of(points)))
    }

    private fun levelReached(before: Level, after: Level): Achievement.LevelReached? {
        if (after.number <= before.number) return null
        val stage = Growth.stageOf(after)
        return Achievement.LevelReached(after.number, stage.takeIf { it > Growth.stageOf(before) })
    }
}
