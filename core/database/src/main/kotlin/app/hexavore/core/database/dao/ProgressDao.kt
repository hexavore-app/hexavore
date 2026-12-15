package app.hexavore.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import app.hexavore.core.database.entity.ProgressEntity
import app.hexavore.core.database.entity.UnlockedBadgeEntity
import kotlinx.coroutines.flow.Flow

/** La progression : trois planchers et les paliers franchis. */
@Dao
interface ProgressDao {
    @Query("SELECT * FROM progress WHERE id = :id")
    fun observeProgress(id: String = ProgressEntity.SINGLETON): Flow<ProgressEntity?>

    @Query("SELECT * FROM unlocked_badge ORDER BY unlocked_on ASC")
    fun observeBadges(): Flow<List<UnlockedBadgeEntity>>

    @Upsert
    suspend fun upsert(progress: ProgressEntity)

    /**
     * Range un palier sans toucher à celui qui y est : `IGNORE` garde la date où il est
     * tombé.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun unlock(badge: UnlockedBadgeEntity)

    /** Les points du palier sont récupérés ; rien sur un palier absent. */
    @Query("UPDATE unlocked_badge SET claimed = 1 WHERE badge = :badge")
    suspend fun claim(badge: String)
}
