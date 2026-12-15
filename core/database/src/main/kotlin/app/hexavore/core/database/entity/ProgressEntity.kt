package app.hexavore.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * La progression, en une ligne (`id = "singleton"`) : trois planchers que le journal ne
 * retrouverait pas, et qui ne descendent jamais. Le reste se recalcule.
 */
@Entity(tableName = "progress")
data class ProgressEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String = SINGLETON,
    @ColumnInfo(name = "points")
    val points: Long,
    @ColumnInfo(name = "best_streak")
    val bestStreak: Int,
    @ColumnInfo(name = "best_perfect_streak")
    val bestPerfectStreak: Int,
) {
    companion object {
        const val SINGLETON = "singleton"
    }
}

/**
 * Un palier franchi et son jour, clé sur le nom du palier. Un palier retiré du code laisse
 * sa ligne, pour qu'une restauration ancienne la retrouve. [claimed] : ses points sont
 * récupérés ; une ligne d'avant la version 10 l'est.
 */
@Entity(tableName = "unlocked_badge")
data class UnlockedBadgeEntity(
    @PrimaryKey
    @ColumnInfo(name = "badge")
    val badge: String,
    @ColumnInfo(name = "unlocked_on")
    val unlockedOn: String,
    @ColumnInfo(name = "claimed", defaultValue = "1")
    val claimed: Boolean = true,
)
