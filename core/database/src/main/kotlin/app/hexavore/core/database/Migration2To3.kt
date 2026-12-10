package app.hexavore.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

private const val FROM_VERSION = 2
private const val TO_VERSION = 3

/**
 * Version 2 → 3 : le profil, le journal de poids et les objectifs versionnés. Rien
 * d'existant n'est touché, aucune donnée par défaut n'est écrite.
 *
 * « Au plus un objectif actif » est tenu par un index unique sur `active_key` (`1` tant
 * qu'il court, son identifiant une fois clos) : SQLite ne compare jamais deux `NULL` comme
 * égaux, un index sur `ended_at` ne contraindrait rien.
 */
internal object Migration2To3 : Migration(FROM_VERSION, TO_VERSION) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.createProfile()
        db.createWeightLog()
        db.createGoals()
    }

    private fun SupportSQLiteDatabase.createProfile() = execSQL(
        """
        CREATE TABLE IF NOT EXISTS `profile` (
            `id` TEXT NOT NULL,
            `birth_date` TEXT NOT NULL,
            `sex` TEXT NOT NULL,
            `height_cm` REAL NOT NULL,
            `activity_level` TEXT NOT NULL,
            `unit_system` TEXT NOT NULL,
            `created_at` INTEGER NOT NULL,
            `updated_at` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
        )
        """.trimIndent(),
    )

    private fun SupportSQLiteDatabase.createWeightLog() {
        execSQL(
            """
            CREATE TABLE IF NOT EXISTS `weight_entry` (
                `id` TEXT NOT NULL,
                `date` TEXT NOT NULL,
                `weight_kg` REAL NOT NULL,
                `created_at` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_weight_entry_date` ON `weight_entry` (`date`)")
    }

    private fun SupportSQLiteDatabase.createGoals() {
        execSQL(
            """
            CREATE TABLE IF NOT EXISTS `goal` (
                `id` TEXT NOT NULL,
                `started_at` TEXT NOT NULL,
                `ended_at` TEXT,
                `active_key` TEXT NOT NULL,
                `origin` TEXT NOT NULL,
                `strategy` TEXT NOT NULL,
                `target_weight_kg` REAL,
                `target_date` TEXT,
                `kcal` REAL NOT NULL,
                `protein_g` REAL NOT NULL,
                `carb_g` REAL NOT NULL,
                `sugar_g` REAL NOT NULL,
                `fat_g` REAL NOT NULL,
                `fiber_g` REAL NOT NULL,
                `manual_fields` TEXT NOT NULL,
                `created_at` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_goal_active_key` ON `goal` (`active_key`)")
        execSQL("CREATE INDEX IF NOT EXISTS `index_goal_started_at` ON `goal` (`started_at`)")
    }
}
