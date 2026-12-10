package app.hexavore.core.database.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import app.hexavore.core.database.entity.FavoriteComponentEntity
import app.hexavore.core.database.entity.FavoriteDishEntity
import kotlinx.coroutines.flow.Flow

/** Un favori et ses composants, tels que Room sait les assembler en une lecture. */
data class FavoriteWithComponents(
    @Embedded val favorite: FavoriteDishEntity,
    @Relation(parentColumn = "id", entityColumn = "favorite_id")
    val components: List<FavoriteComponentEntity>,
)

/**
 * Les plats favoris. Les composants sont triés à la lecture par le mapper : `@Relation` ne
 * garantit aucun ordre.
 */
@Dao
interface FavoriteDishDao {
    /** Les plus utilisés d'abord, puis par nom : deux favoris jamais rejoués gardent un ordre stable. */
    @Transaction
    @Query("SELECT * FROM favorite_dish ORDER BY use_count DESC, name_search ASC")
    fun observeAll(): Flow<List<FavoriteWithComponents>>

    @Transaction
    @Query("SELECT * FROM favorite_dish WHERE id = :id")
    suspend fun byId(id: String): FavoriteWithComponents?

    /**
     * Un autre favori porte-t-il ce nom normalisé ? `IS NOT` et non `<>` : `id <> NULL`
     * n'est jamais vrai, et une création ne trouverait rien.
     */
    @Query("SELECT EXISTS(SELECT 1 FROM favorite_dish WHERE name_search = :nameSearch AND id IS NOT :excluding)")
    suspend fun nameTaken(nameSearch: String, excluding: String?): Boolean

    /** Écrit un favori et remplace ses composants, en une transaction. */
    @Transaction
    suspend fun save(favorite: FavoriteDishEntity, components: List<FavoriteComponentEntity>) {
        upsert(favorite)
        deleteComponentsOf(favorite.id)
        upsertComponents(components)
    }

    @Upsert
    suspend fun upsert(favorite: FavoriteDishEntity)

    @Upsert
    suspend fun upsertComponents(components: List<FavoriteComponentEntity>)

    @Query("DELETE FROM favorite_component WHERE favorite_id = :favoriteId")
    suspend fun deleteComponentsOf(favoriteId: String)

    @Query("DELETE FROM favorite_dish WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE favorite_dish SET use_count = use_count + 1 WHERE id = :id")
    suspend fun markUsed(id: String)

    /**
     * Détache les plats qui citaient ce favori, en un `UPDATE`. Ici parce que la question
     * porte sur le favori.
     */
    @Query("UPDATE dish SET favorite_id = NULL WHERE favorite_id = :favorite")
    suspend fun unlinkFromDishes(favorite: String)
}
