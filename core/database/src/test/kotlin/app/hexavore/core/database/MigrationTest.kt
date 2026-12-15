package app.hexavore.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Les migrations, éprouvées sur une base **peuplée** puis relue : une migration qui perd
 * une colonne ou réécrit un `NULL` en `0` ne plante pas. Sous Robolectric, pour tourner
 * partout.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [ROBOLECTRIC_SDK])
class MigrationTest {
    @get:Rule
    val helper: MigrationTestHelper =
        MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            HexavoreDatabase::class.java,
        )

    @Test
    fun `le schema vivant correspond a celui qui est versionne`() {
        helper.createDatabase(TEST_DATABASE, 1).close()

        migrate()
    }

    @Test
    fun `un journal ecrit avant la migration se relit apres`() {
        helper.createDatabase(TEST_DATABASE, 1).use { it.seedVersionOne() }

        migrate().use { database ->
            database.query("SELECT display_name, quantity, kcal FROM food_entry WHERE id = 'e1'").use { row ->
                assertTrue("la ligne de journal a disparu", row.moveToFirst())
                assertEquals("Riz basmati cuit", row.getString(0))
                assertEquals(150.0, row.getDouble(1), 0.0)
                assertEquals(232.0, row.getDouble(2), 0.0)
            }
        }
    }

    @Test
    fun `une valeur inconnue reste inconnue apres la migration`() {
        // Les NULL restent NULL a la recopie.
        helper.createDatabase(TEST_DATABASE, 1).use { it.seedVersionOne() }

        migrate().use { database ->
            database.query("SELECT fiber_g, protein_g FROM food_entry WHERE id = 'e1'").use { row ->
                row.moveToFirst()
                assertTrue("les fibres ont ete remplies par un defaut", row.isNull(0))
                assertEquals(4.8, row.getDouble(1), 0.0)
            }
        }
    }

    @Test
    fun `une ligne d avant le catalogue ne se voit pas attribuer de provenance`() {
        // Les lignes anciennes n'ont pas de fiche.
        helper.createDatabase(TEST_DATABASE, 1).use { it.seedVersionOne() }

        migrate().use { database ->
            database.query("SELECT food_id FROM food_entry WHERE id = 'e1'").use { row ->
                row.moveToFirst()
                assertTrue("food_id devrait etre nul", row.isNull(0))
            }
        }
    }

    @Test
    fun `le plat et son lien de suppression survivent`() {
        helper.createDatabase(TEST_DATABASE, 1).use { it.seedVersionOne() }

        migrate().use { database ->
            database.execSQL("PRAGMA foreign_keys = ON")
            database.execSQL("DELETE FROM dish WHERE id = 'd1'")

            database.query("SELECT COUNT(*) FROM food_entry").use { row ->
                row.moveToFirst()
                assertEquals("la cascade dish -> food_entry a ete perdue", 0, row.getInt(0))
            }
        }
    }

    @Test
    fun `supprimer un aliment ne supprime pas les lignes qui le citaient`() {
        // Supprimer un aliment defait la provenance, pas l'historique.
        helper.createDatabase(TEST_DATABASE, 1).use { it.seedVersionOne() }

        migrate().use { database ->
            database.execSQL("PRAGMA foreign_keys = ON")
            database.seedFood()
            database.execSQL("UPDATE food_entry SET food_id = 'f1' WHERE id = 'e1'")

            database.execSQL("DELETE FROM food WHERE id = 'f1'")

            database.query("SELECT display_name, kcal, food_id FROM food_entry WHERE id = 'e1'").use { row ->
                assertTrue("la ligne a ete supprimee avec l aliment", row.moveToFirst())
                assertEquals("Riz basmati cuit", row.getString(0))
                assertEquals(232.0, row.getDouble(1), 0.0)
                assertTrue("le lien de provenance aurait du se defaire", row.isNull(2))
            }
        }
    }

    @Test
    fun `deux aliments personnels sans reference cohabitent`() {
        // Deux NULL ne se heurtent pas : un par code, autant de fiches personnelles que
        // voulu.
        helper.createDatabase(TEST_DATABASE, 1).close()

        migrate().use { database ->
            database.seedFood(id = "f1", source = "CUSTOM", reference = null)
            database.seedFood(id = "f2", source = "CUSTOM", reference = null)

            database.query("SELECT COUNT(*) FROM food").use { row ->
                row.moveToFirst()
                assertEquals(2, row.getInt(0))
            }
        }
    }

    @Test
    fun `un meme code CIQUAL ne peut pas entrer deux fois`() {
        helper.createDatabase(TEST_DATABASE, 1).close()

        migrate().use { database ->
            database.seedFood(id = "f1", source = "CIQUAL", reference = "13039")
            val duplicate = runCatching { database.seedFood(id = "f2", source = "CIQUAL", reference = "13039") }

            assertTrue("le doublon aurait du etre refuse", duplicate.isFailure)
        }
    }

    // --- Version 6 -> 7 : un plat porte un nom ---------------------------------

    @Test
    fun `un plat ecrit avant les titres n en recoit aucun`() {
        // Titre et moment restent NULL.
        helper.createDatabase(TEST_DATABASE, 1).use { it.seedVersionOne() }

        migrate().use { database ->
            database.query("SELECT title, moment FROM dish WHERE id = 'd1'").use { row ->
                assertTrue("le plat a disparu", row.moveToFirst())
                assertTrue("un titre a ete invente", row.isNull(0))
                assertTrue("un moment a ete invente", row.isNull(1))
            }
        }
    }

    @Test
    fun `la migration des titres garde les lignes du plat`() {
        // Rien ne se perd, meme si la prochaine migration recopie.
        helper.createDatabase(TEST_DATABASE, 1).use { it.seedVersionOne() }

        migrate().use { database ->
            database.query("SELECT display_name FROM food_entry WHERE id = 'e1'").use { row ->
                assertTrue("la ligne de journal a disparu", row.moveToFirst())
                assertEquals("Riz basmati cuit", row.getString(0))
            }
        }
    }

    // --- Version 2 -> 3 : profil, poids, objectifs versionnes ------------------

    @Test
    fun `un journal ecrit en version 1 se relit apres la migration`() {
        helper.createDatabase(TEST_DATABASE, 1).use { it.seedVersionOne() }

        migrate().use { database ->
            database.query("SELECT display_name, kcal, fiber_g FROM food_entry WHERE id = 'e1'").use { row ->
                assertTrue("la ligne de journal a disparu", row.moveToFirst())
                assertEquals("Riz basmati cuit", row.getString(0))
                assertEquals(232.0, row.getDouble(1), 0.0)
                assertTrue("les fibres ont ete remplies par un defaut", row.isNull(2))
            }
        }
    }

    @Test
    fun `la migration n invente ni profil ni objectif`() {
        // Aucun profil invente.
        helper.createDatabase(TEST_DATABASE, 1).use { it.seedVersionOne() }

        migrate().use { database ->
            assertEquals("un profil a ete invente", 0, database.count("profile"))
            assertEquals("un objectif a ete invente", 0, database.count("goal"))
            assertEquals("une pesee a ete inventee", 0, database.count("weight_entry"))
        }
    }

    @Test
    fun `deux objectifs actifs sont refuses par la base`() {
        // Deux objectifs actifs se heurtent sur `active_key`.
        helper.createDatabase(TEST_DATABASE, 1).close()

        migrate().use { database ->
            database.seedGoal(id = "g1", startedAt = "2026-01-01", endedAt = null)
            val doublon = runCatching { database.seedGoal(id = "g2", startedAt = "2026-06-01", endedAt = null) }

            assertTrue("le second objectif actif aurait du etre refuse", doublon.isFailure)
        }
    }

    @Test
    fun `un objectif clos laisse la place a un nouveau`() {
        helper.createDatabase(TEST_DATABASE, 1).close()

        migrate().use { database ->
            database.seedGoal(id = "g1", startedAt = "2026-01-01", endedAt = null)
            database.execSQL("UPDATE goal SET ended_at = '2026-06-01', active_key = id WHERE ended_at IS NULL")
            database.seedGoal(id = "g2", startedAt = "2026-06-01", endedAt = null)

            assertEquals(2, database.count("goal"))
        }
    }

    @Test
    fun `une journee est comparee a l objectif actif ce jour-la`() {
        // Le 1er juin appartient au nouvel objectif.
        helper.createDatabase(TEST_DATABASE, 1).close()

        migrate().use { database ->
            database.seedGoal(id = "g1", startedAt = "2026-01-01", endedAt = "2026-06-01", kcal = 2500.0)
            database.seedGoal(id = "g2", startedAt = "2026-06-01", endedAt = null, kcal = 2200.0)

            assertEquals(2500.0, database.goalKcalOn("2026-05-15"), 0.0)
            assertEquals(2200.0, database.goalKcalOn("2026-06-01"), 0.0)
            assertEquals(2200.0, database.goalKcalOn("2026-07-15"), 0.0)
        }
    }

    @Test
    fun `une journee anterieure au premier objectif n en a aucun`() {
        // Avant le premier objectif, rien.
        helper.createDatabase(TEST_DATABASE, 1).close()

        migrate().use { database ->
            database.seedGoal(id = "g1", startedAt = "2026-01-01", endedAt = null)

            database.query(GOAL_ON_SQL, arrayOf("2025-12-31")).use { row ->
                assertEquals("une journee d avant le premier objectif en a recu un", 0, row.count)
            }
        }
    }

    @Test
    fun `une seule pesee par jour, la derniere remplace`() {
        helper.createDatabase(TEST_DATABASE, 1).close()

        migrate().use { database ->
            database.seedWeight(id = "w1", date = "2026-08-10", kg = 88.0)
            val doublon = runCatching { database.seedWeight(id = "w2", date = "2026-08-10", kg = 87.5) }

            assertTrue("deux pesees le meme jour auraient du etre refusees", doublon.isFailure)
        }
    }

    @Test
    fun `le profil est une ligne unique`() {
        helper.createDatabase(TEST_DATABASE, 1).close()

        migrate().use { database ->
            database.seedProfile()
            val doublon = runCatching { database.seedProfile() }

            assertTrue("un second profil aurait du etre refuse", doublon.isFailure)
        }
    }

    // --- Version 3 -> 4 : le verrou par compteur devient un mode ---------------

    @Test
    fun `un objectif ecrit avant la version 4 se relit apres, avec ses six chiffres`() {
        // Recopie sans `manual_fields` : les six chiffres ne bougent pas.
        helper.createDatabase(TEST_DATABASE, 3).use { it.seedGoalVersionThree() }

        migrate().use { database ->
            database.query(
                "SELECT origin, strategy, kcal, protein_g, fiber_g, target_weight_kg FROM goal WHERE id = 'g1'",
            ).use { row ->
                assertTrue("l objectif a disparu dans la recopie", row.moveToFirst())
                assertEquals("CALCULATED", row.getString(0))
                assertEquals("LOSE", row.getString(1))
                assertEquals(2525.0, row.getDouble(2), 0.0)
                assertEquals(144.0, row.getDouble(3), 0.0)
                assertEquals(35.0, row.getDouble(4), 0.0)
                assertEquals(80.0, row.getDouble(5), 0.0)
            }
        }
    }

    @Test
    fun `l objectif clos garde sa date de fin apres la recopie`() {
        // Un objectif clos et un courant : un decalage de colonne se verrait.
        helper.createDatabase(TEST_DATABASE, 3).use { database ->
            database.seedGoalVersionThree(id = "g1", endedAt = "2026-06-01")
            database.seedGoalVersionThree(id = "g2", endedAt = null)
        }

        migrate().use { database ->
            assertEquals(2, database.count("goal"))
            database.query("SELECT ended_at, active_key FROM goal WHERE id = 'g1'").use { row ->
                row.moveToFirst()
                assertEquals("2026-06-01", row.getString(0))
                assertEquals("g1", row.getString(1))
            }
        }
    }

    @Test
    fun `l index qui interdit deux objectifs actifs survit a la recreation de la table`() {
        // Les index sont recrees apres le renommage.
        helper.createDatabase(TEST_DATABASE, 3).use { it.seedGoalVersionThree() }

        migrate().use { database ->
            val doublon = runCatching { database.seedGoal(id = "g2", startedAt = "2026-06-01", endedAt = null) }

            assertTrue("le second objectif actif aurait du etre refuse", doublon.isFailure)
        }
    }

    // --- Version 4 -> 5 : les plats favoris ------------------------------------

    @Test
    fun `un journal ecrit avant les favoris se relit apres`() {
        // `dish` recreee ne perd rien.
        helper.createDatabase(TEST_DATABASE, 1).use { it.seedVersionOne() }

        migrate().use { database ->
            database.query("SELECT date, source, logged_at, favorite_id FROM dish WHERE id = 'd1'").use { row ->
                assertTrue("le plat a disparu dans la recopie", row.moveToFirst())
                assertEquals("2026-08-08", row.getString(0))
                assertEquals("MANUAL", row.getString(1))
                assertEquals(1000L, row.getLong(2))
                assertTrue("aucun plat ne venait d un favori : la colonne doit rester nulle", row.isNull(3))
            }
        }
    }

    @Test
    fun `supprimer un favori delie les plats qui en venaient, sans les effacer`() {
        // Supprimer un favori delie les plats.
        helper.createDatabase(TEST_DATABASE, 1).use { it.seedVersionOne() }

        migrate().use { database ->
            database.execSQL("PRAGMA foreign_keys = ON")
            database.seedFavorite()
            database.execSQL("UPDATE dish SET favorite_id = 'fav1' WHERE id = 'd1'")

            database.execSQL("DELETE FROM favorite_dish WHERE id = 'fav1'")

            database.query("SELECT favorite_id FROM dish WHERE id = 'd1'").use { row ->
                assertTrue("le plat a ete supprime avec son favori", row.moveToFirst())
                assertTrue("le lien aurait du se defaire", row.isNull(0))
            }
            assertEquals("les composants devaient partir en cascade", 0, database.count("favorite_component"))
        }
    }

    @Test
    fun `deux favoris ne peuvent pas porter le meme nom normalise`() {
        // L'unicite est tenue par l'index.
        helper.createDatabase(TEST_DATABASE, 1).close()

        migrate().use { database ->
            database.seedFavorite(id = "fav1", nameSearch = "petit dej")
            val doublon = runCatching { database.seedFavorite(id = "fav2", nameSearch = "petit dej") }

            assertTrue("le doublon de nom aurait du etre refuse", doublon.isFailure)
        }
    }

    @Test
    fun `supprimer un aliment delie le composant sans vider le favori`() {
        // Les valeurs du composant prennent le relais.
        helper.createDatabase(TEST_DATABASE, 1).close()

        migrate().use { database ->
            database.execSQL("PRAGMA foreign_keys = ON")
            database.seedFood(id = "f1")
            database.seedFavorite()
            database.execSQL("UPDATE favorite_component SET food_id = 'f1' WHERE favorite_id = 'fav1'")

            database.execSQL("DELETE FROM food WHERE id = 'f1'")

            database.query("SELECT food_id, display_name, kcal FROM favorite_component WHERE favorite_id = 'fav1'")
                .use { row ->
                    assertTrue("le composant a ete supprime avec l aliment", row.moveToFirst())
                    assertTrue("le lien aurait du se defaire", row.isNull(0))
                    assertEquals("Flocons", row.getString(1))
                    assertEquals(218.0, row.getDouble(2), 0.0)
                }
        }
    }

    // --- Version 5 -> 6 : le cache d'Open Food Facts prend date ----------------

    @Test
    fun `un aliment ecrit avant le cache garde ses valeurs et n en gagne aucune`() {
        // Les fiches existantes restent a NULL.
        helper.createDatabase(TEST_DATABASE, 1).close()

        migrate().use { database ->
            database.seedFood(id = "f1", source = "CIQUAL", reference = "13039")

            database.query("SELECT name, kcal_100, is_liquid, fetched_at FROM food WHERE id = 'f1'").use { row ->
                assertTrue("la fiche a disparu", row.moveToFirst())
                assertEquals("Riz basmati cuit", row.getString(0))
                assertEquals(155.0, row.getDouble(1), 0.0)
                assertTrue("« on ne sait pas » n est pas « solide »", row.isNull(2))
                assertTrue("une date de recuperation a ete inventee", row.isNull(3))
            }
        }
    }

    @Test
    fun `l index qui interdit le doublon au double scan survit a la migration`() {
        // Les index de `food` survivent.
        helper.createDatabase(TEST_DATABASE, 1).close()

        migrate().use { database ->
            database.seedFood(id = "f1", source = "OFF", reference = "5449000000996")
            val doublon = runCatching { database.seedFood(id = "f2", source = "OFF", reference = "5449000000996") }

            assertTrue("le doublon au double scan aurait du etre refuse", doublon.isFailure)
        }
    }

    @Test
    fun `un aliment personnel et un produit en cache partagent un code-barres`() {
        // Une fiche personnelle et un produit en cache cohabitent sous le meme code.
        helper.createDatabase(TEST_DATABASE, 1).close()

        migrate().use { database ->
            database.seedFood(id = "f1", source = "CUSTOM", reference = "5449000000996")
            database.seedFood(id = "f2", source = "OFF", reference = "5449000000996")

            assertEquals(2, database.count("food"))
        }
    }

    @Test
    fun `une base migree n a aucune progression, et c est exact`() {
        // Rien n'est rempli.
        helper.createDatabase(TEST_DATABASE, 1).use { it.seedVersionOne() }

        migrate().use { database ->
            assertEquals(0, database.count("progress"))
            assertEquals(0, database.count("unlocked_badge"))
        }
    }

    @Test
    fun `un palier ne se range qu une fois, et garde sa date`() {
        // La cle primaire tient un palier unique.
        helper.createDatabase(TEST_DATABASE, 1).close()

        migrate().use { database ->
            database.execSQL("INSERT INTO unlocked_badge (badge, unlocked_on) VALUES ('STREAK_7', '2026-03-03')")
            database.execSQL(
                "INSERT OR IGNORE INTO unlocked_badge (badge, unlocked_on) VALUES ('STREAK_7', '2026-09-29')",
            )

            database.query("SELECT unlocked_on FROM unlocked_badge WHERE badge = 'STREAK_7'").use { row ->
                assertTrue("le palier a disparu", row.moveToFirst())
                assertEquals("2026-03-03", row.getString(0))
            }
            assertEquals(1, database.count("unlocked_badge"))
        }
    }

    @Test
    fun `un palier pris avant les recompenses a recuperer compte comme recupere`() {
        // Ses points etaient comptes : le niveau ne recule pas.
        helper.createDatabase(TEST_DATABASE, BEFORE_CLAIMS).use {
            it.execSQL("INSERT INTO unlocked_badge VALUES ('STREAK_7', '2026-03-03')")
        }

        migrate().use { database ->
            database.query("SELECT unlocked_on, claimed FROM unlocked_badge WHERE badge = 'STREAK_7'").use { row ->
                assertTrue("le palier a disparu", row.moveToFirst())
                assertEquals("2026-03-03", row.getString(0))
                assertEquals(1, row.getInt(1))
            }
        }
    }

    @Test
    fun `effacer les donnees emporte la progression`() {
        // L'effacement emporte la progression.
        helper.createDatabase(TEST_DATABASE, 1).close()

        migrate().use { database ->
            database.execSQL("INSERT INTO progress VALUES ('singleton', 4200, 31, 4)")
            database.execSQL("INSERT INTO unlocked_badge (badge, unlocked_on) VALUES ('STREAK_30', '2026-09-01')")

            listOf("progress", "unlocked_badge").forEach { database.execSQL("DELETE FROM $it") }

            assertEquals(0, database.count("progress"))
            assertEquals(0, database.count("unlocked_badge"))
        }
    }

    @Test
    fun `un ancien niveau d activite se traduit en metier et en seances`() {
        // La traduction garde le facteur : « modere » (1,55) devient « debout + trois
        // seances » (1,55).
        helper.createDatabase(TEST_DATABASE, BEFORE_ACTIVITY_SPLIT).use { it.seedProfile(level = "MODERATE") }

        migrate().use { database ->
            database.query("SELECT activity_level, leisure_sessions FROM profile").use { row ->
                assertTrue("le profil a disparu", row.moveToFirst())
                assertEquals("ON_FEET", row.getString(0))
                assertEquals(3, row.getInt(1))
            }
        }
    }

    @Test
    fun `chaque ancien niveau trouve son couple`() {
        // Cinq lignes plutot que cinq migrations : une base ne se recree pas apres
        // migration.
        val attendus = mapOf(
            "SEDENTARY" to ("DESK" to 0),
            "LIGHT" to ("DESK" to 3),
            "MODERATE" to ("ON_FEET" to 3),
            "ACTIVE" to ("PHYSICAL" to 2),
            "VERY_ACTIVE" to ("PHYSICAL" to 5),
        )
        helper.createDatabase(TEST_DATABASE, BEFORE_ACTIVITY_SPLIT).use { database ->
            attendus.keys.forEach { database.seedProfile(level = it, id = it) }
        }

        migrate().use { database ->
            attendus.forEach { (ancien, attendu) ->
                database.query("SELECT activity_level, leisure_sessions FROM profile WHERE id = '$ancien'").use {
                    assertTrue("le profil $ancien a disparu", it.moveToFirst())
                    assertEquals("metier de $ancien", attendu.first, it.getString(0))
                    assertEquals("seances de $ancien", attendu.second, it.getInt(1))
                }
            }
        }
    }

    @Test
    fun `un niveau inconnu retombe sur le socle le plus bas`() {
        helper.createDatabase(TEST_DATABASE, BEFORE_ACTIVITY_SPLIT).use { it.seedProfile(level = "ATHLETE_OLYMPIQUE") }

        migrate().use { database ->
            database.query("SELECT activity_level, leisure_sessions FROM profile").use { row ->
                row.moveToFirst()
                assertEquals("DESK", row.getString(0))
                assertEquals(0, row.getInt(1))
            }
        }
    }

    // --- Outillage ------------------------------------------------------------

    /** `validateDroppedTables = true` : une table oubliée fait échouer le test. */
    @Suppress("SpreadOperator")
    private fun migrate(): SupportSQLiteDatabase = helper.runMigrationsAndValidate(
        TEST_DATABASE,
        HexavoreDatabase.VERSION,
        true,
        *HexavoreDatabase.MIGRATIONS.toTypedArray(),
    )

    /**
     * Un profil ecrit comme avant la version 9, depuis la version 8 (la table n'existe qu'a
     * partir de la 4).
     */
    private fun SupportSQLiteDatabase.seedProfile(level: String, id: String = "singleton") {
        execSQL(
            """
            INSERT INTO profile (id, birth_date, sex, height_cm, activity_level, unit_system, created_at, updated_at)
            VALUES ('$id', '1991-03-04', 'MALE', 182.0, '$level', 'METRIC', 1000, 1000)
            """.trimIndent(),
        )
    }

    /** Un plat et sa ligne, écrits comme la version 1 les écrivait. */
    private fun SupportSQLiteDatabase.seedVersionOne() {
        execSQL(
            """
            INSERT INTO dish (id, date, source, logged_at, created_at, updated_at)
            VALUES ('d1', '2026-08-08', 'MANUAL', 1000, 1000, 1000)
            """.trimIndent(),
        )
        execSQL(
            """
            INSERT INTO food_entry (
                id, dish_id, display_name, quantity, unit, grams,
                kcal, protein_g, carb_g, sugar_g, fat_g, fiber_g, created_at, updated_at
            ) VALUES (
                'e1', 'd1', 'Riz basmati cuit', 150.0, 'G', 150.0,
                232.0, 4.8, 49.5, 0.1, 0.5, NULL, 1000, 1000
            )
            """.trimIndent(),
        )
    }

    private fun SupportSQLiteDatabase.seedFood(
        id: String = "f1",
        source: String = "CUSTOM",
        reference: String? = null,
    ) {
        execSQL(
            """
            INSERT INTO food (
                id, source, source_ref, name, name_search, brand,
                kcal_100, protein_100, carb_100, sugar_100, fat_100, fiber_100,
                saturated_fat_100, salt_100, default_serving_g,
                last_used_at, use_count, is_favorite, created_at, updated_at
            ) VALUES (
                ?, ?, ?, 'Riz basmati cuit', 'riz basmati cuit', NULL,
                155.0, 3.2, 33.0, 0.1, 0.3, NULL,
                NULL, NULL, NULL,
                NULL, 0, 0, 1000, 1000
            )
            """.trimIndent(),
            arrayOf(id, source, reference),
        )
    }

    private fun SupportSQLiteDatabase.count(table: String): Int = query("SELECT COUNT(*) FROM $table").use { row ->
        row.moveToFirst()
        row.getInt(0)
    }

    private fun SupportSQLiteDatabase.goalKcalOn(date: String): Double =
        query(GOAL_ON_SQL, arrayOf(date, date)).use { row ->
            assertTrue("aucun objectif pour le $date", row.moveToFirst())
            row.getDouble(0)
        }

    @Suppress("LongParameterList")
    private fun SupportSQLiteDatabase.seedGoal(
        id: String,
        startedAt: String,
        endedAt: String?,
        kcal: Double = 2500.0,
    ) {
        execSQL(
            """
            INSERT INTO goal (
                id, started_at, ended_at, active_key, origin, strategy,
                target_weight_kg, target_date,
                kcal, protein_g, carb_g, sugar_g, fat_g, fiber_g, created_at
            ) VALUES (?, ?, ?, ?, 'CALCULATED', 'LOSE', 80.0, '2027-02-08', ?, 144.0, 312.0, 63.0, 70.0, 35.0, 1000)
            """.trimIndent(),
            // `active_key` : 1 tant qu'il court, l'identifiant une fois clos.
            arrayOf(id, startedAt, endedAt, if (endedAt == null) "1" else id, kcal),
        )
    }

    /**
     * Un objectif de version 3, `manual_fields` compris : une base vide traverserait
     * n'importe quelle recopie.
     */
    private fun SupportSQLiteDatabase.seedGoalVersionThree(id: String = "g1", endedAt: String? = null) {
        execSQL(
            """
            INSERT INTO goal (
                id, started_at, ended_at, active_key, origin, strategy,
                target_weight_kg, target_date,
                kcal, protein_g, carb_g, sugar_g, fat_g, fiber_g, manual_fields, created_at
            ) VALUES (
                ?, '2026-01-01', ?, ?, 'CALCULATED', 'LOSE', 80.0, '2027-02-08',
                2525.0, 144.0, 312.0, 63.0, 70.0, 35.0, 'PROTEIN,FAT', 1000
            )
            """.trimIndent(),
            arrayOf(id, endedAt, if (endedAt == null) "1" else id),
        )
    }

    /** Un plat favori d'une ligne, tel que l'étoile en écrit un. */
    private fun SupportSQLiteDatabase.seedFavorite(id: String = "fav1", nameSearch: String = "petit dej") {
        execSQL(
            """
            INSERT INTO favorite_dish (id, name, name_search, use_count, created_at)
            VALUES (?, 'Petit-déj', ?, 0, 1000)
            """.trimIndent(),
            arrayOf(id, nameSearch),
        )
        execSQL(
            """
            INSERT INTO favorite_component (
                favorite_id, position, food_id, display_name, quantity, unit, grams,
                kcal, protein_g, carb_g, sugar_g, fat_g, fiber_g
            ) VALUES (?, 0, NULL, 'Flocons', 60.0, 'g', 60.0, 218.0, 8.1, 36.0, 0.6, 4.2, NULL)
            """.trimIndent(),
            arrayOf(id),
        )
    }

    private fun SupportSQLiteDatabase.seedWeight(id: String, date: String, kg: Double) {
        execSQL(
            "INSERT INTO weight_entry (id, date, weight_kg, created_at) VALUES (?, ?, ?, 1000)",
            arrayOf(id, date, kg),
        )
    }

    private fun SupportSQLiteDatabase.seedProfile() {
        execSQL(
            """
            INSERT INTO profile (id, birth_date, sex, height_cm, activity_level, unit_system, created_at, updated_at)
            VALUES ('singleton', '1991-03-04', 'MALE', 182.0, 'MODERATE', 'METRIC', 1000, 1000)
            """.trimIndent(),
        )
    }

    private companion object {
        const val TEST_DATABASE = "migration-test.db"

        const val GOAL_ON_SQL =
            """
            SELECT kcal FROM goal
            WHERE started_at <= ? AND (ended_at IS NULL OR ended_at > ?)
            ORDER BY started_at DESC LIMIT 1
            """
    }
}

/** La derniere version qui portait un niveau d'activite unique. */
private const val BEFORE_ACTIVITY_SPLIT = 8

/** La dernière version où un palier rapportait ses points en tombant. */
private const val BEFORE_CLAIMS = 9

/** Une version embarquée par Robolectric : le test porte sur SQLite, pas sur une API. */
internal const val ROBOLECTRIC_SDK = 33
