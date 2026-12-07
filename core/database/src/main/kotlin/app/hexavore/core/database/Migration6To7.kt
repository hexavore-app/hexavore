package app.hexavore.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

private const val FROM_VERSION = 6
private const val TO_VERSION = 7

/**
 * Version 6 → 7 : `dish.title` et `dish.moment`, laissés à `NULL` (le moment se déduit
 * alors de l'heure). `ADD COLUMN` suffit ; index et clé étrangère intacts.
 */
internal object Migration6To7 : Migration(FROM_VERSION, TO_VERSION) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `dish` ADD COLUMN `title` TEXT")
        db.execSQL("ALTER TABLE `dish` ADD COLUMN `moment` TEXT")
    }
}
