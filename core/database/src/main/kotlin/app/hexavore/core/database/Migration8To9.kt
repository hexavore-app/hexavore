package app.hexavore.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

private const val FROM_VERSION = 8
private const val TO_VERSION = 9

/**
 * Version 8 → 9 : l'activité en deux réponses. `leisure_sessions` arrive, et
 * `activity_level` passe d'un niveau unique à un métier, traduit ici plutôt qu'à chaque
 * lecture.
 *
 * Les séances se calculent depuis l'ancien niveau, donc **avant** sa réécriture. Le facteur
 * est conservé à deux centièmes près ; les objectifs écrits ne bougent pas.
 */
internal object Migration8To9 : Migration(FROM_VERSION, TO_VERSION) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `profile` ADD COLUMN `leisure_sessions` INTEGER NOT NULL DEFAULT 0")

        // Les seances d'abord : elles lisent l'ancien niveau.
        db.execSQL(
            """
            UPDATE `profile` SET `leisure_sessions` = CASE `activity_level`
                WHEN 'SEDENTARY' THEN 0
                WHEN 'LIGHT' THEN 3
                WHEN 'MODERATE' THEN 3
                WHEN 'ACTIVE' THEN 2
                WHEN 'VERY_ACTIVE' THEN 5
                ELSE 0
            END
            """.trimIndent(),
        )
        db.execSQL(
            """
            UPDATE `profile` SET `activity_level` = CASE `activity_level`
                WHEN 'SEDENTARY' THEN 'DESK'
                WHEN 'LIGHT' THEN 'DESK'
                WHEN 'MODERATE' THEN 'ON_FEET'
                WHEN 'ACTIVE' THEN 'PHYSICAL'
                WHEN 'VERY_ACTIVE' THEN 'PHYSICAL'
                ELSE 'DESK'
            END
            """.trimIndent(),
        )
    }
}
