package app.hexavore.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Une fiche d'aliment : CIQUAL **copiée** à la première consommation, Open Food Facts en
 * cache, ou personnelle.
 *
 * Cette table ne calcule rien : le journal fige ses macros et ne les relit jamais d'ici.
 * Pour les huit teneurs, **`null` signifie inconnu, jamais zéro**.
 */
@Entity(
    tableName = "food",
    indices = [
        // Unique, et partiel en pratique : SQLite ne tient jamais deux NULL pour egaux. Un
        // seul par code, autant de fiches personnelles que voulu.
        Index(value = ["source", "source_ref"], unique = true),
        // Pour « Recents ».
        Index(value = ["last_used_at"]),
    ],
)
data class FoodEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    /** `CIQUAL`, `OFF` ou `CUSTOM`. */
    @ColumnInfo(name = "source")
    val source: String,
    /** Code CIQUAL ou code-barres. `null` pour un aliment personnel sans origine. */
    @ColumnInfo(name = "source_ref")
    val sourceRef: String?,
    @ColumnInfo(name = "name")
    val name: String,
    /** Le nom sous forme cherchable, stocké pour ne pas normaliser à chaque frappe. */
    @ColumnInfo(name = "name_search")
    val nameSearch: String,
    @ColumnInfo(name = "brand")
    val brand: String?,
    @ColumnInfo(name = "kcal_100")
    val kcal100: Double?,
    @ColumnInfo(name = "protein_100")
    val protein100: Double?,
    @ColumnInfo(name = "carb_100")
    val carb100: Double?,
    @ColumnInfo(name = "sugar_100")
    val sugar100: Double?,
    @ColumnInfo(name = "fat_100")
    val fat100: Double?,
    @ColumnInfo(name = "fiber_100")
    val fiber100: Double?,
    /** Stockées, non affichées en v1 : la donnée est là, la prendre coûte zéro. */
    @ColumnInfo(name = "saturated_fat_100")
    val saturatedFat100: Double?,
    @ColumnInfo(name = "salt_100")
    val salt100: Double?,
    /** Quantité proposée à l'ouverture de la fiche. `null` vaut 100 g. */
    @ColumnInfo(name = "default_serving_g")
    val defaultServingG: Double?,
    /** `null` : on ne sait pas. Aucun lecteur pour l'instant. */
    @ColumnInfo(name = "is_liquid")
    val isLiquid: Boolean?,
    /**
     * Quand la fiche a été récupérée d'Open Food Facts, `null` sinon. Aucun lecteur pour
     * l'instant : un instant non noté ne se retrouve pas.
     */
    @ColumnInfo(name = "fetched_at")
    val fetchedAt: Long?,
    /** `null` tant que l'aliment n'a jamais servi : « Récents » filtre là-dessus. */
    @ColumnInfo(name = "last_used_at")
    val lastUsedAt: Long?,
    @ColumnInfo(name = "use_count")
    val useCount: Int,
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
