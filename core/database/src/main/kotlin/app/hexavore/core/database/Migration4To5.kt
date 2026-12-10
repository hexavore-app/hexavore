package app.hexavore.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

private const val FROM_VERSION = 4
private const val TO_VERSION = 5

/**
 * Version 4 → 5 : les plats favoris, et `dish.favorite_id`.
 *
 * `dish` est recréée : SQLite n'ajoute pas de clé étrangère après coup. Room migre avec
 * `PRAGMA foreign_keys = FALSE` puis lance `foreign_key_check`, ce qui rend le `DROP` /
 * `RENAME` sûr pour `food_entry` (en `CASCADE`). Le test de cascade `dish → food_entry`
 * garde cette propriété.
 */
internal object Migration4To5 : Migration(FROM_VERSION, TO_VERSION) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.createFavorites()
        db.linkDishesToFavorites()
    }

    private fun SupportSQLiteDatabase.createFavorites() {
        execSQL(
            """
            CREATE TABLE IF NOT EXISTS `favorite_dish` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `name_search` TEXT NOT NULL,
                `use_count` INTEGER NOT NULL,
                `created_at` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        // L'unicite porte sur le nom normalise.
        execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_favorite_dish_name_search` ON `favorite_dish` (`name_search`)",
        )
        execSQL("CREATE INDEX IF NOT EXISTS `index_favorite_dish_use_count` ON `favorite_dish` (`use_count`)")

        execSQL(
            """
            CREATE TABLE IF NOT EXISTS `favorite_component` (
                `favorite_id` TEXT NOT NULL,
                `position` INTEGER NOT NULL,
                `food_id` TEXT,
                `display_name` TEXT NOT NULL,
                `quantity` REAL NOT NULL,
                `unit` TEXT NOT NULL,
                `grams` REAL NOT NULL,
                `kcal` REAL,
                `protein_g` REAL,
                `carb_g` REAL,
                `sugar_g` REAL,
                `fat_g` REAL,
                `fiber_g` REAL,
                PRIMARY KEY(`favorite_id`, `position`),
                FOREIGN KEY(`favorite_id`) REFERENCES `favorite_dish`(`id`)
                    ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`food_id`) REFERENCES `food`(`id`)
                    ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent(),
        )
        execSQL(
            "CREATE INDEX IF NOT EXISTS `index_favorite_component_favorite_id` ON `favorite_component` (`favorite_id`)",
        )
        execSQL("CREATE INDEX IF NOT EXISTS `index_favorite_component_food_id` ON `favorite_component` (`food_id`)")
    }

    private fun SupportSQLiteDatabase.linkDishesToFavorites() {
        execSQL(
            """
            CREATE TABLE IF NOT EXISTS `dish_new` (
                `id` TEXT NOT NULL,
                `date` TEXT NOT NULL,
                `source` TEXT NOT NULL,
                `logged_at` INTEGER NOT NULL,
                `favorite_id` TEXT,
                `created_at` INTEGER NOT NULL,
                `updated_at` INTEGER NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`favorite_id`) REFERENCES `favorite_dish`(`id`)
                    ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent(),
        )

        // Colonnes nommees une a une : un schema inattendu echoue au lieu de decaler une
        // valeur.
        execSQL(
            """
            INSERT INTO `dish_new` (`id`, `date`, `source`, `logged_at`, `created_at`, `updated_at`)
            SELECT `id`, `date`, `source`, `logged_at`, `created_at`, `updated_at` FROM `dish`
            """.trimIndent(),
        )

        execSQL("DROP TABLE `dish`")
        execSQL("ALTER TABLE `dish_new` RENAME TO `dish`")

        // Les index ne survivent pas a la recreation ; (date, logged_at) porte la lecture
        // la plus frequente.
        execSQL("CREATE INDEX IF NOT EXISTS `index_dish_date_logged_at` ON `dish` (`date`, `logged_at`)")
        execSQL("CREATE INDEX IF NOT EXISTS `index_dish_favorite_id` ON `dish` (`favorite_id`)")
    }
}
