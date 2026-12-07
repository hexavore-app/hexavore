package app.hexavore.core.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import app.hexavore.core.database.entity.DishEntity
import app.hexavore.core.database.entity.FoodEntryEntity
import kotlinx.coroutines.flow.Flow

/** Un plat et ses lignes, tels que Room sait les assembler en une lecture. */
data class DishWithEntries(
    @Embedded val dish: DishEntity,
    @Relation(parentColumn = "id", entityColumn = "dish_id")
    val entries: List<FoodEntryEntity>,
)

/** La date de première écriture d'une ligne, pour ne pas la perdre à la réécriture. */
data class EntryCreation(@ColumnInfo(name = "id") val id: String, @ColumnInfo(name = "created_at") val createdAt: Long)

/**
 * Le journal alimentaire. Lectures en [Flow] (Room notifie), écritures `suspend`. Aucun
 * `SUM` : le domaine totalise et retient les valeurs inconnues.
 */
@Dao
interface DiaryDao {
    @Transaction
    @Query("SELECT * FROM dish WHERE date = :date ORDER BY logged_at ASC")
    fun observeDay(date: String): Flow<List<DishWithEntries>>

    @Transaction
    @Query("SELECT * FROM dish WHERE id = :id")
    suspend fun dish(id: String): DishWithEntries?

    /** Les identifiants seuls : le balayage des photos ne lit rien d'autre. */
    @Query("SELECT id FROM dish")
    suspend fun dishIds(): List<String>

    /**
     * Écrit un plat et remplace ses lignes, en une transaction : un verbe pour créer,
     * modifier et restaurer. Les `created_at` du plat et des lignes sont préservés. Les
     * lignes sont effacées puis réinsérées : une ligne retirée à l'écran disparaît.
     */
    @Transaction
    suspend fun saveDish(dish: DishEntity, entries: List<FoodEntryEntity>) {
        val dishCreatedAt = dishCreatedAt(dish.id) ?: dish.createdAt
        val entryCreatedAt = entryCreationTimes(dish.id).associate { it.id to it.createdAt }

        upsertDish(dish.copy(createdAt = dishCreatedAt))
        deleteEntriesOfDish(dish.id)
        insertEntries(entries.map { it.copy(createdAt = entryCreatedAt[it.id] ?: it.createdAt) })
    }

    @Query("DELETE FROM dish WHERE id = :id")
    suspend fun deleteDish(id: String)

    // Les details de [saveDish], publics parce que Room l'impose. Ne pas appeler seuls.

    @Upsert
    suspend fun upsertDish(dish: DishEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntries(entries: List<FoodEntryEntity>)

    @Query("DELETE FROM food_entry WHERE dish_id = :dishId")
    suspend fun deleteEntriesOfDish(dishId: String)

    @Query("SELECT created_at FROM dish WHERE id = :id")
    suspend fun dishCreatedAt(id: String): Long?

    @Query("SELECT id, created_at FROM food_entry WHERE dish_id = :dishId")
    suspend fun entryCreationTimes(dishId: String): List<EntryCreation>
}
