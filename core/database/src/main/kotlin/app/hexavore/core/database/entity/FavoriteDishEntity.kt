package app.hexavore.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Un plat enregistré pour être rejoué. L'unicité porte sur `name_search` (normalisé comme
 * la recherche) : « Petit-déj » et « petit dej » ne se distinguent pas. Le cas d'usage la
 * vérifie aussi, pour répondre une phrase.
 */
@Entity(
    tableName = "favorite_dish",
    indices = [
        Index(value = ["name_search"], unique = true),
        Index(value = ["use_count"]),
    ],
)
data class FavoriteDishEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    /** Tel qu'il a été tapé. C'est lui qu'on lit dans la liste. */
    @ColumnInfo(name = "name")
    val name: String,
    /** Normalisé. C'est lui qui décide de l'unicité et que la recherche compare. */
    @ColumnInfo(name = "name_search")
    val nameSearch: String,
    @ColumnInfo(name = "use_count")
    val useCount: Int,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

/**
 * Une ligne de plat favori, clé `(favorite_id, position)`. `food_id` en `SET NULL` : les
 * six valeurs écrites ici prennent alors le relais.
 */
@Entity(
    tableName = "favorite_component",
    primaryKeys = ["favorite_id", "position"],
    foreignKeys = [
        ForeignKey(
            entity = FavoriteDishEntity::class,
            parentColumns = ["id"],
            childColumns = ["favorite_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = FoodEntity::class,
            parentColumns = ["id"],
            childColumns = ["food_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index(value = ["favorite_id"]), Index(value = ["food_id"])],
)
data class FavoriteComponentEntity(
    @ColumnInfo(name = "favorite_id")
    val favoriteId: String,
    /** L'ordre des lignes dans le plat. Une liste qui se réordonne à chaque rejeu déroute. */
    @ColumnInfo(name = "position")
    val position: Int,
    /** La fiche citée, ou `NULL` pour une ligne tapée à la main — ou dont la fiche a disparu. */
    @ColumnInfo(name = "food_id")
    val foodId: String?,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "quantity")
    val quantity: Double,
    @ColumnInfo(name = "unit")
    val unit: String,
    @ColumnInfo(name = "grams")
    val grams: Double,
    /** Les six valeurs au jour de l'enregistrement. `NULL` reste inconnu, jamais zéro. */
    @ColumnInfo(name = "kcal")
    val kcal: Double?,
    @ColumnInfo(name = "protein_g")
    val proteinG: Double?,
    @ColumnInfo(name = "carb_g")
    val carbG: Double?,
    @ColumnInfo(name = "sugar_g")
    val sugarG: Double?,
    @ColumnInfo(name = "fat_g")
    val fatG: Double?,
    @ColumnInfo(name = "fiber_g")
    val fiberG: Double?,
)
