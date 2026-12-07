package app.hexavore.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import app.hexavore.core.database.entity.FoodEntity
import kotlinx.coroutines.flow.Flow

/**
 * Ce que l'utilisateur a marqué sur une fiche : mangée, épinglée. Sert `RecentFoods`,
 * `FavoriteFoods` et l'écriture de `FoodUsage`.
 */
@Dao
interface FoodMarksDao {
    /**
     * Les aliments déjà mangés, du plus récent au plus ancien. `last_used_at IS NOT NULL`
     * écarte une fiche créée ou scannée sans être mangée.
     */
    @Query("SELECT * FROM food WHERE last_used_at IS NOT NULL ORDER BY last_used_at DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<FoodEntity>>

    @Query("SELECT * FROM food WHERE is_favorite = 1 ORDER BY name")
    fun observeFavorites(): Flow<List<FoodEntity>>

    /** En SQL, pour qu'un incrément ne se perde pas entre deux saisies. */
    @Query("UPDATE food SET last_used_at = :usedAt, use_count = use_count + 1, updated_at = :usedAt WHERE id = :id")
    suspend fun markUsed(id: String, usedAt: Long)

    @Query("UPDATE food SET is_favorite = :favorite, updated_at = :updatedAt WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean, updatedAt: Long)
}
