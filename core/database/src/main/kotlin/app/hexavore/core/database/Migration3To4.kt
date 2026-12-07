package app.hexavore.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

private const val FROM_VERSION = 3
private const val TO_VERSION = 4

/**
 * Version 3 → 4 : `goal.manual_fields` disparaît, remplacé par le mode `origin`.
 *
 * La table est recréée : `DROP COLUMN` n'existe qu'à partir de SQLite 3.35 (Android 14), et
 * `minSdk` est 26. Les objectifs existants sont tous `CALCULATED`.
 */
internal object Migration3To4 : Migration(FROM_VERSION, TO_VERSION) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `goal_new` (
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
                `created_at` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )

        // Colonnes nommees une a une : un schema inattendu echoue au lieu de decaler une
        // valeur.
        db.execSQL(
            """
            INSERT INTO `goal_new` (
                `id`, `started_at`, `ended_at`, `active_key`, `origin`, `strategy`,
                `target_weight_kg`, `target_date`, `kcal`, `protein_g`, `carb_g`,
                `sugar_g`, `fat_g`, `fiber_g`, `created_at`
            )
            SELECT
                `id`, `started_at`, `ended_at`, `active_key`, `origin`, `strategy`,
                `target_weight_kg`, `target_date`, `kcal`, `protein_g`, `carb_g`,
                `sugar_g`, `fat_g`, `fiber_g`, `created_at`
            FROM `goal`
            """.trimIndent(),
        )

        db.execSQL("DROP TABLE `goal`")
        db.execSQL("ALTER TABLE `goal_new` RENAME TO `goal`")

        // Les index ne survivent pas a la recreation. L'unique sur `active_key` tient « au
        // plus un objectif actif ».
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_goal_active_key` ON `goal` (`active_key`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_started_at` ON `goal` (`started_at`)")
    }
}
