package app.hexavore.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import app.hexavore.core.database.entity.GoalEntity
import app.hexavore.core.database.entity.ProfileEntity
import app.hexavore.core.database.entity.WeightEntryEntity
import kotlinx.coroutines.flow.Flow

/** Le profil unique et le journal de poids. */
@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = :id")
    fun observeProfile(id: String = ProfileEntity.SINGLETON): Flow<ProfileEntity?>

    @Upsert
    suspend fun upsert(profile: ProfileEntity)

    /** La dernière pesée du jour le plus récent : le poids actuel du calcul. */
    @Query("SELECT * FROM weight_entry ORDER BY date DESC LIMIT 1")
    fun observeLatestWeight(): Flow<WeightEntryEntity?>

    /** Croissant : c'est l'ordre de la courbe, qui se lit de gauche a droite. */
    @Query("SELECT * FROM weight_entry ORDER BY date ASC")
    fun observeAllWeights(): Flow<List<WeightEntryEntity>>

    /** `REPLACE` par l'index unique sur `date` : la dernière pesée du jour remplace. */
    @Upsert
    suspend fun upsertWeight(entry: WeightEntryEntity)

    @Query("DELETE FROM weight_entry WHERE date = :date")
    suspend fun deleteWeightOn(date: String)
}

/** Les objectifs, et le seul chemin d'écriture qui tient l'invariant. */
@Dao
interface GoalDao {
    /** L'objectif qui couvre cette journée : début inclus, fin exclue. */
    @Query(
        """
        SELECT * FROM goal
        WHERE started_at <= :date AND (ended_at IS NULL OR ended_at > :date)
        ORDER BY started_at DESC LIMIT 1
        """,
    )
    fun observeGoalOn(date: String): Flow<GoalEntity?>

    /**
     * Toutes les versions, la plus recente d'abord, pour qu'un calendrier choisisse en
     * memoire.
     */
    @Query("SELECT * FROM goal ORDER BY started_at DESC")
    fun observeAllGoals(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goal WHERE ended_at IS NULL LIMIT 1")
    fun observeCurrent(): Flow<GoalEntity?>

    /**
     * Clôt l'objectif courant puis écrit le nouveau, en une transaction : ni deux actifs
     * (l'index les refuse), ni aucun.
     */
    @Transaction
    suspend fun replace(goal: GoalEntity) {
        closeCurrent(goal.startedAt)
        insert(goal)
    }

    @Query("UPDATE goal SET ended_at = :date, active_key = id WHERE ended_at IS NULL")
    suspend fun closeCurrent(date: String)

    @Upsert
    suspend fun insert(goal: GoalEntity)
}
