package app.hexavore.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Le profil, en une ligne (`id = "singleton"`) : il entre dans un calcul, part dans la
 * sauvegarde et se migre. La date de naissance est stockée, jamais l'âge. Le poids vit dans
 * `weight_entry`.
 */
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String = SINGLETON,
    @ColumnInfo(name = "birth_date")
    val birthDate: String,
    @ColumnInfo(name = "sex")
    val sex: String,
    @ColumnInfo(name = "height_cm")
    val heightCm: Double,
    /**
     * Le métier (`DESK`, `ON_FEET`, `PHYSICAL`), sous l'ancien nom de colonne : la renommer
     * aurait recréé la table et cassé les sauvegardes.
     */
    @ColumnInfo(name = "activity_level")
    val activityLevel: String,
    /** Les séances de sport par semaine, de 0 à 5. */
    @ColumnInfo(name = "leisure_sessions")
    val leisureSessions: Int,
    /** Affichage seulement. Le stockage est **toujours** métrique. */
    @ColumnInfo(name = "unit_system")
    val unitSystem: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
) {
    companion object {
        const val SINGLETON = "singleton"
    }
}

/**
 * Une pesée. `date` est unique : la dernière du jour remplace, sinon un jour pèserait trois
 * fois dans la moyenne.
 */
@Entity(tableName = "weight_entry", indices = [Index(value = ["date"], unique = true)])
data class WeightEntryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "date")
    val date: String,
    @ColumnInfo(name = "weight_kg")
    val weightKg: Double,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

/**
 * Un objectif, **versionné** : jamais modifié en place, l'ancien reçoit `ended_at`.
 *
 * Au plus une ligne active, tenu par l'index unique sur `active_key` : SQLite ne compare
 * jamais deux `NULL` comme égaux.
 */
@Entity(
    tableName = "goal",
    indices = [
        Index(value = ["active_key"], unique = true),
        Index(value = ["started_at"]),
    ],
)
data class GoalEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "started_at")
    val startedAt: String,
    @ColumnInfo(name = "ended_at")
    val endedAt: String?,
    /**
     * `1` tant que l'objectif court, l'identifiant une fois clos. Redondant exprès : Room
     * n'exprime pas d'index partiel, et la base doit **refuser** deux actifs.
     */
    @ColumnInfo(name = "active_key")
    val activeKey: String,
    @ColumnInfo(name = "origin")
    val origin: String,
    @ColumnInfo(name = "strategy")
    val strategy: String,
    @ColumnInfo(name = "target_weight_kg")
    val targetWeightKg: Double?,
    @ColumnInfo(name = "target_date")
    val targetDate: String?,
    @ColumnInfo(name = "kcal")
    val kcal: Double,
    @ColumnInfo(name = "protein_g")
    val proteinG: Double,
    @ColumnInfo(name = "carb_g")
    val carbG: Double,
    @ColumnInfo(name = "sugar_g")
    val sugarG: Double,
    @ColumnInfo(name = "fat_g")
    val fatG: Double,
    @ColumnInfo(name = "fiber_g")
    val fiberG: Double,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
) {
    companion object {
        /** La valeur d'`active_key` d'un objectif qui court. Il ne peut y en avoir qu'un. */
        const val ACTIVE = "1"
    }
}
