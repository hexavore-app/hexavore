package app.hexavore.domain.usecase

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryAdjustmentSettings
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.core.testing.InMemoryProfiles
import app.hexavore.core.testing.InMemoryWeightLog
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntryId
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.FoodEntry
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.GoalId
import app.hexavore.domain.goal.GoalOrigin
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.nutrition.Macros
import app.hexavore.domain.profile.Activity
import app.hexavore.domain.profile.Sex
import app.hexavore.domain.profile.UserProfile
import app.hexavore.domain.profile.WeeklySessions
import app.hexavore.domain.profile.WeightEntry
import app.hexavore.domain.profile.WorkActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

/**
 * L'adaptation hebdomadaire, et le silence comme cas normal. Le décor annonce 0,5 kg par
 * semaine et en perd 0,1 ; chaque test retire une pièce.
 */
class SuggestGoalAdjustmentTest {
    private val weights = InMemoryWeightLog()
    private val diary = InMemoryDiaryRepository()
    private val goals = InMemoryGoals()
    private val profiles = InMemoryProfiles()
    private val settings = InMemoryAdjustmentSettings()

    // --- Le cas ou la carte parait ----------------------------------------------

    @Test
    fun `un ecart persistant sur un journal tenu donne une suggestion`() = runTest {
        decor()

        val suggestion = suggest().first()

        assertNotNull(suggestion, "l'ecart est de 0,3 kg par semaine, deux semaines de suite")
        assertEquals(-0.2, suggestion!!.actualWeeklyKg, TOLERANCE)
        assertEquals(-0.5, suggestion.aimedWeeklyKg, TOLERANCE)
    }

    @Test
    fun `perdre moins que prevu fait baisser l objectif`() = runTest {
        decor()

        val suggestion = suggest().first()!!

        assertTrue(suggestion.deltaKcal < 0, "on mange trop pour le rythme vise, or delta = ${suggestion.deltaKcal}")
        assertEquals(suggestion.current.kcal + suggestion.deltaKcal, suggestion.proposed.kcal, TOLERANCE)
    }

    @Test
    fun `la correction est bornee a cent cinquante kilocalories`() = runTest {
        // La correction est bornee : pas de surcorrection.
        decor()

        assertEquals(-150, suggest().first()!!.deltaKcal)
    }

    @Test
    fun `un garde-fou a le dernier mot sur la correction`() = runTest {
        // Rabotee par le garde-fou, et la carte annonce le chiffre rabote.
        decor(kcal = SOUS_LE_GARDE_FOU)

        val delta = suggest().first()!!.deltaKcal

        assertTrue(delta < 0, "on mange toujours trop pour le rythme vise, or delta = $delta")
        assertTrue(delta > -MAX_CORRECTION, "le garde-fou a mordu, or la correction vaut $delta")
    }

    @Test
    fun `une correction entierement absorbee ne se propose pas`() = runTest {
        // Rabotee a zero : rien a proposer.
        decor(kcal = SUR_LE_GARDE_FOU)

        assertNull(suggest().first())
    }

    @Test
    fun `un garde-fou ne retourne jamais la correction`() = runTest {
        // Le garde-fou annule une correction, jamais ne l'inverse.
        decor(kcal = SOUS_LA_BORNE_DU_JOUR)

        assertNull(suggest().first(), "proposer de manger plus a qui ne perd pas assez")
    }

    // --- Adherence ---------------------------------------------------------------

    @Test
    fun `un journal troue ne declenche rien`() = runTest {
        // Neuf jours sur quatorze : trop peu.
        decor(joursNotes = 9)

        assertNull(suggest().first())
    }

    @Test
    fun `dix jours notes sur quatorze suffisent`() = runTest {
        decor(joursNotes = 10)

        assertNotNull(suggest().first(), "70 % exactement : le seuil appartient au verdict du haut")
    }

    // --- Persistance --------------------------------------------------------------

    @Test
    fun `un ecart d une seule semaine ne declenche rien`() = runTest {
        // Une seule semaine ne prouve rien.
        decor(perteHebdoKg = listOf(0.5, 0.5, 0.2))

        assertNull(suggest().first())
    }

    @Test
    fun `deux ecarts de sens opposes ne sont pas une persistance`() = runTest {
        // Une oscillation ne se corrige pas.
        decor(perteHebdoKg = listOf(0.5, 0.9, 0.2))

        assertNull(suggest().first())
    }

    @Test
    fun `un ecart sous le seuil ne declenche rien`() = runTest {
        // 0,1 kg/semaine d'ecart : du bruit, meme lisse sur sept jours.
        decor(perteHebdoKg = listOf(0.4, 0.4, 0.4))

        assertNull(suggest().first())
    }

    // --- Nombre de pesees ----------------------------------------------------------

    @Test
    fun `deux pesees par semaine ne suffisent pas a une pente`() = runTest {
        decor(peseesParSemaine = 2)

        assertNull(suggest().first(), "sous trois pesees par fenetre, il n'y a pas de pente")
    }

    @Test
    fun `trois pesees par semaine suffisent`() = runTest {
        decor(peseesParSemaine = 3)

        assertNotNull(suggest().first())
    }

    // --- Le silence apres une reponse ----------------------------------------------

    @Test
    fun `ne plus proposer fait taire l adaptation`() = runTest {
        decor()
        settings.stop()

        assertNull(suggest().first())
    }

    @Test
    fun `treize jours apres un refus, la carte se tait encore`() = runTest {
        decor()
        settings.ignored(AUJOURD_HUI.minusDays(13))

        assertNull(suggest().first())
    }

    @Test
    fun `quatorze jours apres un refus, la carte revient`() = runTest {
        decor()
        settings.ignored(AUJOURD_HUI.minusDays(14))

        assertNotNull(suggest().first())
    }

    @Test
    fun `treize jours apres un ajustement accepte, la carte se tait`() = runTest {
        // Deux semaines de silence apres une reponse.
        decor()
        settings.accepted(AUJOURD_HUI.minusDays(13))

        assertNull(suggest().first())
    }

    // --- Ce qui manque -------------------------------------------------------------

    @Test
    fun `sans objectif courant, il n y a rien a corriger`() = runTest {
        decor(objectif = false)

        assertNull(suggest().first())
    }

    @Test
    fun `un objectif sans poids cible n annonce aucune trajectoire`() = runTest {
        decor(cible = null)

        assertNull(suggest().first(), "sans cap annonce, il n'y a rien a quoi comparer")
    }

    @Test
    fun `sans profil, la correction ne peut pas repasser les garde-fous`() = runTest {
        decor(profil = false)

        assertNull(suggest().first())
    }

    // --- Le decor ------------------------------------------------------------------

    private fun suggest() =
        SuggestGoalAdjustment(weights, diary, goals, profiles, settings, FixedClock.atNoon(AUJOURD_HUI))()

    /**
     * Un décor complet, dont chaque test retire une pièce.
     *
     * @param perteHebdoKg la perte par semaine, de la plus ancienne des trois fenêtres à
     *   aujourd'hui.
     */
    private suspend fun decor(
        perteHebdoKg: List<Double> = listOf(0.2, 0.2, 0.2),
        peseesParSemaine: Int = 3,
        joursNotes: Int = ADHERENCE_TOTALE,
        objectif: Boolean = true,
        cible: Double? = POIDS_CIBLE,
        profil: Boolean = true,
        kcal: Double = LOIN_DU_GARDE_FOU,
    ) {
        if (profil) profiles.save(PROFIL)
        if (objectif) goals.replace(objectifDe(cible, kcal))
        // Sans la pesee de depart, aucun cap.
        weights.record(WeightEntry(DEBUT, POIDS_DEPART))
        peser(perteHebdoKg, peseesParSemaine)
        repeat(joursNotes) { noter(AUJOURD_HUI.minusDays(it.toLong())) }
    }

    /** Trois fenêtres de sept jours à rebours : `[J-20, J-14]`, `[J-13, J-7]`, `[J-6, J]`. */
    private suspend fun peser(perteHebdoKg: List<Double>, parSemaine: Int) {
        var poids = POIDS_DEPART
        perteHebdoKg.forEachIndexed { semaine, perte ->
            poids -= perte
            val fin = AUJOURD_HUI.minusDays(((perteHebdoKg.size - 1 - semaine) * SEMAINE).toLong())
            repeat(parSemaine) { weights.record(WeightEntry(fin.minusDays(it.toLong()), poids)) }
        }
    }

    private suspend fun noter(date: LocalDate) {
        diary.save(
            Dish(
                id = DishId("plat-$date"),
                date = date,
                loggedAt = Instant.parse("2026-08-22T12:00:00Z"),
                source = EntrySource.MANUAL,
                entries = listOf(
                    FoodEntry(
                        id = EntryId("ligne-$date"),
                        dishId = DishId("plat-$date"),
                        displayName = "Riz",
                        quantity = 100.0,
                        unit = "g",
                        grams = 100.0,
                        macros = Macros(
                            kcal = 130.0,
                            protein = 3.0,
                            carbs = 28.0,
                            sugars = 0.1,
                            fat = 0.3,
                            fiber = 0.4,
                        ),
                    ),
                ),
            ),
        )
    }

    private fun objectifDe(cible: Double?, kcal: Double) = Goal(
        id = GoalId("g"),
        startedAt = DEBUT,
        origin = GoalOrigin.CALCULATED,
        strategy = GoalStrategy.LOSE,
        targetWeightKg = cible,
        // Dix kilos en cent-quarante jours, soit un demi-kilo par semaine.
        targetDate = DEBUT.plusDays(140),
        daily = DailyGoal(kcal = kcal, protein = 150.0, carbs = 255.0, sugars = 60.0, fat = 67.0, fiber = 30.0),
    )

    private companion object {
        val AUJOURD_HUI: LocalDate = LocalDate.of(2026, 8, 22)

        /** Avant les trois fenêtres de pesées, pour que le cap parte d'un poids connu. */
        val DEBUT: LocalDate = AUJOURD_HUI.minusDays(30)

        const val SEMAINE = 7
        const val POIDS_DEPART = 90.0
        const val POIDS_CIBLE = 80.0
        const val ADHERENCE_TOTALE = 14
        const val TOLERANCE = 1e-9
        const val MAX_CORRECTION = 150

        /**
         * Distances à la borne des 25 % (≈ 2 164 kcal pour une dépense de ≈ 2 885) : la
         * correction passe entière, rabotée, ou annulée.
         */
        const val LOIN_DU_GARDE_FOU = 2400.0
        const val SOUS_LE_GARDE_FOU = 2200.0
        const val SUR_LE_GARDE_FOU = 2164.0

        /** Sous la borne d'aujourd'hui : là où elle était quand la dépense valait ≈ 2 867 kcal. */
        const val SOUS_LA_BORNE_DU_JOUR = 2150.0

        val PROFIL = UserProfile(
            birthDate = LocalDate.of(1991, 3, 4),
            sex = Sex.MALE,
            heightCm = 182.0,
            activity = Activity(WorkActivity.ON_FEET, WeeklySessions(3)),
        )
    }
}
