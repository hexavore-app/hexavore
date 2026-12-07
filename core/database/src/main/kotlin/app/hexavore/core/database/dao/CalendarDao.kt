package app.hexavore.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * La relecture d'un historique, par plages de jours. Aucun `SUM` : le domaine totalise et
 * retient les valeurs inconnues.
 */
@Dao
interface CalendarDao {
    /**
     * Les plats d'une plage, bornes incluses. Les dates `AAAA-MM-JJ` en texte se comparent
     * dans l'ordre chronologique : ce format est imposé.
     */
    @Transaction
    @Query("SELECT * FROM dish WHERE date BETWEEN :from AND :to ORDER BY date ASC, logged_at ASC")
    fun observeRange(from: String, to: String): Flow<List<DishWithEntries>>
}
