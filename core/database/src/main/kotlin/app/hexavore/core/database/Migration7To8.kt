package app.hexavore.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

private const val FROM_VERSION = 7
private const val TO_VERSION = 8

/**
 * Version 7 → 8 : `progress` (trois planchers, une ligne) et `unlocked_badge`. Rien n'est
 * rempli : la progression se recalcule depuis le journal au premier affichage, et l'absence
 * de ligne vaut trois zéros.
 */
internal object Migration7To8 : Migration(FROM_VERSION, TO_VERSION) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `progress` (
                `id` TEXT NOT NULL,
                `points` INTEGER NOT NULL,
                `best_streak` INTEGER NOT NULL,
                `best_perfect_streak` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `unlocked_badge` (
                `badge` TEXT NOT NULL,
                `unlocked_on` TEXT NOT NULL,
                PRIMARY KEY(`badge`)
            )
            """.trimIndent(),
        )
    }
}
