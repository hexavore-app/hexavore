package app.hexavore.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 1 → 2 : le catalogue d'aliments.
 *
 * `food_entry.food_id` arrive à `NULL` (lignes tapées à la main). `SET NULL` et non
 * `CASCADE` : supprimer un aliment ne doit pas amputer l'historique. La table est recopiée
 * plutôt qu'altérée par `ADD COLUMN ... REFERENCES`, dont la contrainte dépend de `PRAGMA
 * foreign_keys` au moment de l'exécution.
 */
internal object Migration1To2 : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.createFoodCatalogue()
        db.linkEntriesToFoods()
    }

    private fun SupportSQLiteDatabase.createFoodCatalogue() {
        execSQL(
            """
            CREATE TABLE IF NOT EXISTS `food` (
                `id` TEXT NOT NULL,
                `source` TEXT NOT NULL,
                `source_ref` TEXT,
                `name` TEXT NOT NULL,
                `name_search` TEXT NOT NULL,
                `brand` TEXT,
                `kcal_100` REAL,
                `protein_100` REAL,
                `carb_100` REAL,
                `sugar_100` REAL,
                `fat_100` REAL,
                `fiber_100` REAL,
                `saturated_fat_100` REAL,
                `salt_100` REAL,
                `default_serving_g` REAL,
                `last_used_at` INTEGER,
                `use_count` INTEGER NOT NULL,
                `is_favorite` INTEGER NOT NULL,
                `created_at` INTEGER NOT NULL,
                `updated_at` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_food_source_source_ref` ON `food` (`source`, `source_ref`)")
        execSQL("CREATE INDEX IF NOT EXISTS `index_food_last_used_at` ON `food` (`last_used_at`)")
    }

    private fun SupportSQLiteDatabase.linkEntriesToFoods() {
        execSQL(
            """
            CREATE TABLE IF NOT EXISTS `food_entry_new` (
                `id` TEXT NOT NULL,
                `dish_id` TEXT NOT NULL,
                `food_id` TEXT,
                `display_name` TEXT NOT NULL,
                `quantity` REAL NOT NULL,
                `unit` TEXT NOT NULL,
                `grams` REAL NOT NULL,
                `kcal` REAL NOT NULL,
                `protein_g` REAL,
                `carb_g` REAL,
                `sugar_g` REAL,
                `fat_g` REAL,
                `fiber_g` REAL,
                `created_at` INTEGER NOT NULL,
                `updated_at` INTEGER NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`dish_id`) REFERENCES `dish`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE ,
                FOREIGN KEY(`food_id`) REFERENCES `food`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent(),
        )
        execSQL(
            """
            INSERT INTO `food_entry_new` (
                `id`, `dish_id`, `food_id`, `display_name`, `quantity`, `unit`, `grams`,
                `kcal`, `protein_g`, `carb_g`, `sugar_g`, `fat_g`, `fiber_g`,
                `created_at`, `updated_at`
            )
            SELECT
                `id`, `dish_id`, NULL, `display_name`, `quantity`, `unit`, `grams`,
                `kcal`, `protein_g`, `carb_g`, `sugar_g`, `fat_g`, `fiber_g`,
                `created_at`, `updated_at`
            FROM `food_entry`
            """.trimIndent(),
        )
        execSQL("DROP TABLE `food_entry`")
        execSQL("ALTER TABLE `food_entry_new` RENAME TO `food_entry`")
        execSQL("CREATE INDEX IF NOT EXISTS `index_food_entry_dish_id` ON `food_entry` (`dish_id`)")
        execSQL("CREATE INDEX IF NOT EXISTS `index_food_entry_food_id` ON `food_entry` (`food_id`)")
    }
}
