package app.hexavore.data.backup

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * La forme du fichier, distincte des types du domaine : renommer une propriété ne rend pas
 * les anciennes sauvegardes illisibles. Les noms suivent le JSON de `docs/donnees.md`.
 */
@Serializable
internal data class SnapshotDto(
    @SerialName("formatVersion") val formatVersion: Int,
    @SerialName("appVersion") val appVersion: String,
    @SerialName("exportedAt") val exportedAt: String,
    @SerialName("attribution") val attribution: Map<String, String> = emptyMap(),
    @SerialName("profile") val profile: ProfileDto? = null,
    @SerialName("goals") val goals: List<GoalDto> = emptyList(),
    @SerialName("weights") val weights: List<WeightDto> = emptyList(),
    @SerialName("dishes") val dishes: List<DishDto> = emptyList(),
    @SerialName("entries") val entries: List<EntryDto> = emptyList(),
    @SerialName("foods") val foods: List<FoodDto> = emptyList(),
    @SerialName("favorites") val favorites: List<FavoriteDto> = emptyList(),
    @SerialName("adjustment") val adjustment: AdjustmentDto = AdjustmentDto(),
    @SerialName("progress") val progress: ProgressDto = ProgressDto(),
)

@Serializable
internal data class ProfileDto(
    val birthDate: String,
    val sex: String,
    val heightCm: Double,
    val activityLevel: String,
    /**
     * Les séances par semaine, absentes d'un fichier plus ancien : `activityLevel` y porte
     * l'ancien niveau, que la relecture traduit.
     */
    val leisureSessions: Int? = null,
    val unitSystem: String,
)

@Serializable
internal data class GoalDto(
    val id: String,
    val startedAt: String,
    val endedAt: String? = null,
    val origin: String,
    val strategy: String,
    val targetWeightKg: Double? = null,
    val targetDate: String? = null,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val sugars: Double,
    val fat: Double,
    val fiber: Double,
)

@Serializable
internal data class WeightDto(val date: String, val weightKg: Double)

@Serializable
internal data class DishDto(
    val id: String,
    val date: String,
    val source: String,
    val loggedAt: String,
    val favoriteId: String? = null,
    /**
     * Titre et moment, facultatifs : un fichier plus ancien se relit sans eux, sans changer
     * de version.
     */
    val title: String? = null,
    val moment: String? = null,
)

/** Une ligne de journal, à plat ; `dishId` la rattache. */
@Serializable
internal data class EntryDto(
    val id: String,
    val dishId: String,
    val foodId: String? = null,
    val displayName: String,
    val quantity: Double,
    val unit: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double? = null,
    val carbs: Double? = null,
    val sugars: Double? = null,
    val fat: Double? = null,
    val fiber: Double? = null,
)

@Serializable
internal data class FoodDto(
    val id: String,
    val source: String,
    val sourceRef: String? = null,
    val name: String,
    val brand: String? = null,
    val kcal: Double? = null,
    val protein: Double? = null,
    val carbs: Double? = null,
    val sugars: Double? = null,
    val fat: Double? = null,
    val fiber: Double? = null,
    /**
     * Ni portions, ni teneurs complétées, ni rayon, ni titre court : propriétés de la
     * référence, relues par code.
     */
    val defaultServingG: Double? = null,
    val isLiquid: Boolean? = null,
    val fetchedAt: String? = null,
    val lastUsedAt: String? = null,
    val useCount: Int = 0,
    val favorite: Boolean = false,
)

@Serializable
internal data class FavoriteDto(
    val id: String,
    val name: String,
    val useCount: Int = 0,
    val components: List<ComponentDto> = emptyList(),
)

@Serializable
internal data class ComponentDto(
    val foodId: String? = null,
    val name: String,
    val quantity: Double,
    val unit: String,
    val grams: Double,
    val kcal: Double? = null,
    val protein: Double? = null,
    val carbs: Double? = null,
    val sugars: Double? = null,
    val fat: Double? = null,
    val fiber: Double? = null,
)

/** La progression ; tout a un défaut, pour l'ajouter sans changer de version. */
@Serializable
internal data class ProgressDto(
    val points: Long = 0,
    val bestStreak: Int = 0,
    val bestPerfectStreak: Int = 0,
    /** Le nom du palier, et le jour où il est tombé. */
    val badges: Map<String, String> = emptyMap(),
    /** Les paliers dont les points attendent ; absent d'une vieille sauvegarde, tout est récupéré. */
    val unclaimed: List<String> = emptyList(),
)

@Serializable
internal data class AdjustmentDto(
    val enabled: Boolean = true,
    val lastAcceptedOn: String? = null,
    val lastIgnoredOn: String? = null,
)

/** Les licences des deux sources, écrites dans chaque fichier. */
internal val ATTRIBUTION = mapOf(
    "openFoodFacts" to "Contient des données d'Open Food Facts, sous licence ODbL 1.0",
    "ciqual" to "Table CIQUAL 2025 — ANSES, Licence Ouverte Etalab 2.0",
)
