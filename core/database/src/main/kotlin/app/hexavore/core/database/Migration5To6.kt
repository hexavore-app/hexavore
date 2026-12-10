package app.hexavore.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

private const val FROM_VERSION = 5
private const val TO_VERSION = 6

/**
 * Version 5 → 6 : `food.is_liquid` et `food.fetched_at`, nullables et laissées à `NULL`.
 * `ADD COLUMN` suffit : les index de `food` ne sont pas touchés (un test le vérifie quand
 * même).
 */
internal object Migration5To6 : Migration(FROM_VERSION, TO_VERSION) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `food` ADD COLUMN `is_liquid` INTEGER")
        db.execSQL("ALTER TABLE `food` ADD COLUMN `fetched_at` INTEGER")
    }
}
