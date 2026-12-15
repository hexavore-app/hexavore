package app.hexavore.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

private const val FROM_VERSION = 9
private const val TO_VERSION = 10

/**
 * Version 9 → 10 : les paliers se récupèrent. `claimed` arrive, à 1 pour les paliers déjà
 * rangés : leurs points étaient comptés, ils le restent, et le niveau ne recule pas.
 */
internal object Migration9To10 : Migration(FROM_VERSION, TO_VERSION) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `unlocked_badge` ADD COLUMN `claimed` INTEGER NOT NULL DEFAULT 1")
    }
}
