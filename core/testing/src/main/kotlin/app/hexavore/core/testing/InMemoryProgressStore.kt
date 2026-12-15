package app.hexavore.core.testing

import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.ProgressStore
import app.hexavore.domain.progress.StoredProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * La progression figée, en mémoire : les planchers ne descendent pas et un palier garde sa
 * date, comme en base.
 */
class InMemoryProgressStore(initial: StoredProgress = StoredProgress()) : ProgressStore {
    private val state = MutableStateFlow(initial)

    /** Ce qui est rangé, pour qu'un cas l'affirme sans passer par le flux. */
    val stored: StoredProgress get() = state.value

    /** Le nombre d'écritures effectives, pour vérifier qu'un relevé inutile n'écrit rien. */
    var writes: Int = 0
        private set

    override fun observe(): Flow<StoredProgress> = state.asStateFlow()

    override suspend fun raise(points: Long, bestStreak: Int, bestPerfectStreak: Int) {
        val raised = state.value.copy(
            points = maxOf(points, state.value.points),
            bestStreak = maxOf(bestStreak, state.value.bestStreak),
            bestPerfectStreak = maxOf(bestPerfectStreak, state.value.bestPerfectStreak),
        )
        if (raised == state.value) return
        writes++
        state.value = raised
    }

    override suspend fun unlock(badge: Badge, on: LocalDate) {
        if (badge in state.value.unlocked) return
        writes++
        state.value = state.value.copy(
            unlocked = state.value.unlocked + (badge to on),
            unclaimed = state.value.unclaimed + badge,
        )
    }

    override suspend fun claim(badge: Badge) {
        if (badge !in state.value.unclaimed) return
        writes++
        state.value = state.value.copy(unclaimed = state.value.unclaimed - badge)
    }
}
