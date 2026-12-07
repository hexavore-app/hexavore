package app.hexavore.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import app.hexavore.core.database.entity.DishEntity
import app.hexavore.core.database.entity.FavoriteComponentEntity
import app.hexavore.core.database.entity.FavoriteDishEntity
import app.hexavore.core.database.entity.FoodEntity
import app.hexavore.core.database.entity.FoodEntryEntity
import app.hexavore.core.database.entity.GoalEntity
import app.hexavore.core.database.entity.ProfileEntity
import app.hexavore.core.database.entity.ProgressEntity
import app.hexavore.core.database.entity.UnlockedBadgeEntity
import app.hexavore.core.database.entity.WeightEntryEntity

/**
 * Toutes les tables d'un coup, en lecture, sans les filtres des DAO d'écran. Lecture et
 * écriture séparées : la sauvegarde ne lit que celle-ci. Vider passe par
 * [eraseUserData][app.hexavore.core.database.eraseUserData].
 */
@Dao
interface BackupReadDao {
    @Query("SELECT * FROM profile WHERE id = :id")
    suspend fun profile(id: String = ProfileEntity.SINGLETON): ProfileEntity?

    @Query("SELECT * FROM goal ORDER BY started_at ASC")
    suspend fun goals(): List<GoalEntity>

    @Query("SELECT * FROM weight_entry ORDER BY date ASC")
    suspend fun weights(): List<WeightEntryEntity>

    @Transaction
    @Query("SELECT * FROM dish ORDER BY date ASC, logged_at ASC")
    suspend fun dishes(): List<DishWithEntries>

    @Query("SELECT * FROM food ORDER BY name ASC")
    suspend fun foods(): List<FoodEntity>

    @Transaction
    @Query("SELECT * FROM favorite_dish ORDER BY name ASC")
    suspend fun favorites(): List<FavoriteWithComponents>

    @Query("SELECT * FROM progress WHERE id = :id")
    suspend fun progress(id: String = ProgressEntity.SINGLETON): ProgressEntity?

    @Query("SELECT * FROM unlocked_badge ORDER BY unlocked_on ASC")
    suspend fun badges(): List<UnlockedBadgeEntity>
}

/**
 * Les insertions d'une restauration. L'appelant les ordonne selon les clés étrangères
 * (aliments, plats, favoris avant ce qui les cite), dans sa transaction.
 */
@Dao
interface BackupWriteDao {
    @Insert
    suspend fun insertProfile(profile: ProfileEntity)

    @Insert
    suspend fun insertGoals(goals: List<GoalEntity>)

    @Insert
    suspend fun insertWeights(weights: List<WeightEntryEntity>)

    @Insert
    suspend fun insertFoods(foods: List<FoodEntity>)

    @Insert
    suspend fun insertDishes(dishes: List<DishEntity>)

    @Insert
    suspend fun insertEntries(entries: List<FoodEntryEntity>)

    @Insert
    suspend fun insertFavorites(favorites: List<FavoriteDishEntity>)

    @Insert
    suspend fun insertComponents(components: List<FavoriteComponentEntity>)

    @Insert
    suspend fun insertProgress(progress: ProgressEntity)

    @Insert
    suspend fun insertBadges(badges: List<UnlockedBadgeEntity>)
}
