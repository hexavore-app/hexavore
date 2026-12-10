package app.hexavore.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Un plat : plusieurs aliments, entrés en une fois.
 *
 * `source` n'est jamais réécrite : c'est la trace de ce qui a été deviné. `date` est la
 * journée **locale** (ISO-8601, triable), `loggedAt` l'instant UTC en millisecondes, qui
 * ordonne la journée.
 */
@Entity(
    tableName = "dish",
    // La lecture d'une journee dans l'ordre : la requete la plus frequente.
    indices = [Index(value = ["date", "logged_at"]), Index(value = ["favorite_id"])],
    foreignKeys = [
        ForeignKey(
            entity = FavoriteDishEntity::class,
            parentColumns = ["id"],
            childColumns = ["favorite_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
)
data class DishEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "date")
    val date: String,
    @ColumnInfo(name = "source")
    val source: String,
    @ColumnInfo(name = "logged_at")
    val loggedAt: Long,
    /** Le favori dont le plat a été rejoué. `SET NULL` : supprimer le favori délie le plat. */
    @ColumnInfo(name = "favorite_id")
    val favoriteId: String? = null,
    /**
     * Le titre écrit à la main, ou `NULL` : le plat prend alors le nom de son [moment],
     * traduit à l'affichage.
     */
    @ColumnInfo(name = "title")
    val title: String? = null,
    /** Le moment retenu à la saisie, ou `NULL` pour les plats d'avant : l'heure le dit. */
    @ColumnInfo(name = "moment")
    val moment: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
