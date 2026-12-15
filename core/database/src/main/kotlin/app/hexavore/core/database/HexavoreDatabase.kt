package app.hexavore.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import app.hexavore.core.database.dao.BackupReadDao
import app.hexavore.core.database.dao.BackupWriteDao
import app.hexavore.core.database.dao.CalendarDao
import app.hexavore.core.database.dao.DiaryDao
import app.hexavore.core.database.dao.FavoriteDishDao
import app.hexavore.core.database.dao.FoodCitationsDao
import app.hexavore.core.database.dao.FoodDao
import app.hexavore.core.database.dao.FoodMarksDao
import app.hexavore.core.database.dao.GoalDao
import app.hexavore.core.database.dao.ProfileDao
import app.hexavore.core.database.dao.ProgressDao
import app.hexavore.core.database.entity.DishEntity
import app.hexavore.core.database.entity.FavoriteComponentEntity
import app.hexavore.core.database.entity.FavoriteDishEntity
import app.hexavore.core.database.entity.FoodEntity
import app.hexavore.core.database.entity.FoodEntryEntity
import app.hexavore.core.database.entity.GoalEntity
import app.hexavore.core.database.entity.ProfileEntity
import app.hexavore.core.database.entity.ProgressEntity
import app.hexavore.core.database.entity.UnlockedBadgeEntity
import app.hexavore.core.database.entity.WeightEntryEntity

/**
 * La base locale. `exportSchema = true` : le schéma exporté sert de référence aux tests de
 * migration.
 */
@Database(
    entities = [
        DishEntity::class,
        FoodEntryEntity::class,
        FavoriteDishEntity::class,
        FavoriteComponentEntity::class,
        FoodEntity::class,
        ProfileEntity::class,
        WeightEntryEntity::class,
        GoalEntity::class,
        ProgressEntity::class,
        UnlockedBadgeEntity::class,
    ],
    version = HexavoreDatabase.VERSION,
    exportSchema = true,
)
// Une `@Database` unique declare tous les DAO : pas de couture.
@Suppress("TooManyFunctions")
abstract class HexavoreDatabase : RoomDatabase() {
    abstract fun diaryDao(): DiaryDao

    abstract fun calendarDao(): CalendarDao

    abstract fun foodDao(): FoodDao

    abstract fun foodMarksDao(): FoodMarksDao

    abstract fun foodCitationsDao(): FoodCitationsDao

    abstract fun favoriteDishDao(): FavoriteDishDao

    abstract fun profileDao(): ProfileDao

    abstract fun goalDao(): GoalDao

    abstract fun progressDao(): ProgressDao

    /** Toutes les tables d'un coup, pour la sauvegarde et la restauration. */
    abstract fun backupReadDao(): BackupReadDao

    abstract fun backupWriteDao(): BackupWriteDao

    companion object {
        const val VERSION = 10

        const val NAME = "hexavore.db"

        val MIGRATIONS: List<Migration> =
            listOf(
                Migration1To2,
                Migration2To3,
                Migration3To4,
                Migration4To5,
                Migration5To6,
                Migration6To7,
                Migration7To8,
                Migration8To9,
                Migration9To10,
            )

        /**
         * Construit la base.
         *
         * **Jamais de `fallbackToDestructiveMigration`**, même en développement : une
         * migration manquante doit faire échouer le build, pas effacer un journal.
         */
        fun build(context: Context): HexavoreDatabase =
            Room.databaseBuilder(context, HexavoreDatabase::class.java, NAME)
                .apply { MIGRATIONS.forEach { addMigrations(it) } }
                .build()
    }
}
