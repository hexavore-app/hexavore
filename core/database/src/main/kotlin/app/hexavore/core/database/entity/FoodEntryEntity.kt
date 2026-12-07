package app.hexavore.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Un aliment d'un plat, avec ses macros **figées** à l'enregistrement : le journal est un
 * registre d'événements. `null` signifie inconnu, jamais zéro. La source appartient au
 * plat.
 */
@Entity(
    tableName = "food_entry",
    foreignKeys = [
        ForeignKey(
            entity = DishEntity::class,
            parentColumns = ["id"],
            childColumns = ["dish_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = FoodEntity::class,
            parentColumns = ["id"],
            childColumns = ["food_id"],
            // SET NULL et non CASCADE : la ligne survit avec ses macros, seul le lien de
            // provenance se defait.
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index(value = ["dish_id"]), Index(value = ["food_id"])],
)
data class FoodEntryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "dish_id")
    val dishId: String,
    /** La fiche d'origine, ou `null` pour une ligne tapée à la main. Provenance seulement. */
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
    @ColumnInfo(name = "kcal")
    val kcal: Double,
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
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
