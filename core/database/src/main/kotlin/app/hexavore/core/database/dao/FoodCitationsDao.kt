package app.hexavore.core.database.dao

import androidx.room.Dao
import androidx.room.Query

/**
 * Les citations d'une fiche dans le journal : ni au catalogue ([FoodDao]) ni au journal
 * ([DiaryDao]).
 */
@Dao
interface FoodCitationsDao {
    /** Combien d'entrées de journal citent cet aliment, pour prévenir avant de supprimer. */
    @Query("SELECT COUNT(*) FROM food_entry WHERE food_id = :id")
    suspend fun countFor(id: String): Int
}
