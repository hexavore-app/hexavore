package app.hexavore.data.progress

import app.hexavore.core.database.dao.ProgressDao
import app.hexavore.core.database.entity.ProgressEntity
import app.hexavore.core.database.entity.UnlockedBadgeEntity
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.ProgressStore
import app.hexavore.domain.progress.StoredProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * La progression dans Room : planchers et paliers lus ensemble, pour ne jamais montrer un
 * palier sans ses points. Une ligne absente vaut trois zéros ; elle naît au premier relevé
 * utile.
 */
@Singleton
class RoomProgressStore @Inject constructor(
    private val progress: ProgressDao,
    private val dispatchers: DispatcherProvider,
) : ProgressStore {
    override fun observe(): Flow<StoredProgress> =
        combine(progress.observeProgress(), progress.observeBadges()) { row, badges ->
            StoredProgress(
                points = row?.points ?: 0,
                bestStreak = row?.bestStreak ?: 0,
                bestPerfectStreak = row?.bestPerfectStreak ?: 0,
                unlocked = badges.mapNotNull { it.toDomain() }.toMap(),
                unclaimed = badges.filterNot { it.claimed }.mapNotNull { it.toDomain()?.first }.toSet(),
            )
        }.flowOn(dispatchers.io)

    /**
     * Relève les planchers, et n'écrit que s'ils montent : une écriture inutile réémettrait
     * le flux et relancerait le calcul indéfiniment. Un seul `upsert`, sans transaction.
     */
    override suspend fun raise(points: Long, bestStreak: Int, bestPerfectStreak: Int) = withContext(dispatchers.io) {
        val current = progress.observeProgress().first()
        val raised = ProgressEntity(
            points = maxOf(points, current?.points ?: 0),
            bestStreak = maxOf(bestStreak, current?.bestStreak ?: 0),
            bestPerfectStreak = maxOf(bestPerfectStreak, current?.bestPerfectStreak ?: 0),
        )
        if (raised.points == current?.points &&
            raised.bestStreak == current.bestStreak &&
            raised.bestPerfectStreak == current.bestPerfectStreak
        ) {
            return@withContext
        }
        progress.upsert(raised)
    }

    override suspend fun unlock(badge: Badge, on: LocalDate) = withContext(dispatchers.io) {
        progress.unlock(UnlockedBadgeEntity(badge = badge.name, unlockedOn = on.toString(), claimed = false))
    }

    override suspend fun claim(badge: Badge) = withContext(dispatchers.io) {
        progress.claim(badge.name)
    }
}

/**
 * Une ligne de palier relue, ou `null` si le palier n'existe plus dans le code (la ligne
 * reste en base).
 */
private fun UnlockedBadgeEntity.toDomain(): Pair<Badge, LocalDate>? {
    val known = Badge.entries.firstOrNull { it.name == badge } ?: return null
    return runCatching { known to LocalDate.parse(unlockedOn) }.getOrNull()
}
