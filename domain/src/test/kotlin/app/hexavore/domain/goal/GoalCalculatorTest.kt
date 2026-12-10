package app.hexavore.domain.goal

import app.hexavore.core.testing.FixedClock
import app.hexavore.domain.profile.Activity
import app.hexavore.domain.profile.Sex
import app.hexavore.domain.profile.UserProfile
import app.hexavore.domain.profile.WeeklySessions
import app.hexavore.domain.profile.WorkActivity
import app.hexavore.domain.usecase.CalculateDailyGoal
import app.hexavore.domain.usecase.GoalRequest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import kotlin.math.abs

/**
 * L'exemple chiffré de `docs/nutrition.md`, au kcal près. Le contrôle de cohérence
 * énergétique attrape une macro comptée deux fois.
 */
class GoalCalculatorTest {
    private val clock = FixedClock.atNoon(AUJOURD_HUI)
    private val calculate = CalculateDailyGoal(clock)

    @Test
    fun `le metabolisme de base suit Mifflin-St Jeor`() {
        val bmr = EnergyExpenditureCalculator.basalRate(HOMME, POIDS_ACTUEL, AUJOURD_HUI)

        assertEquals(1_847.5, bmr, TOLERANCE)
    }

    @Test
    fun `la depense totale applique le facteur d activite`() {
        val tdee = EnergyExpenditureCalculator.totalExpenditure(HOMME, POIDS_ACTUEL, AUJOURD_HUI)

        assertEquals(2_863.625, tdee, TOLERANCE)
    }

    @Test
    fun `un sexe non precise applique la moyenne des deux formules`() {
        // La variante intermediaire, comme l'annonce l'ecran.
        val homme = EnergyExpenditureCalculator.basalRate(HOMME, POIDS_ACTUEL, AUJOURD_HUI)
        val femme = EnergyExpenditureCalculator.basalRate(HOMME.copy(sex = Sex.FEMALE), POIDS_ACTUEL, AUJOURD_HUI)
        val neutre =
            EnergyExpenditureCalculator.basalRate(HOMME.copy(sex = Sex.UNSPECIFIED), POIDS_ACTUEL, AUJOURD_HUI)

        assertEquals((homme + femme) / 2, neutre, TOLERANCE)
    }

    @Test
    fun `l exemple de reference donne 2525 kcal`() {
        val plan = calculate(HOMME, REFERENCE)

        assertEquals(2_525.0, plan.goal.kcal, TOLERANCE)
        assertFalse(plan.capped, "aucun garde-fou ne doit mordre sur cet exemple")
    }

    @Test
    fun `l exemple de reference donne la repartition publiee`() {
        val plan = calculate(HOMME, REFERENCE)

        assertEquals(144.0, plan.goal.protein, TOLERANCE, "proteines : 1,8 g/kg de poids cible")
        assertEquals(70.0, plan.goal.fat, TOLERANCE, "lipides : 25 % des calories")
        assertEquals(35.0, plan.goal.fiber, TOLERANCE, "fibres : 14 g pour 1 000 kcal")
        assertEquals(312.0, plan.goal.carbs, TOLERANCE, "glucides : le solde, fibres deduites")
        assertEquals(63.0, plan.goal.sugars, TOLERANCE, "sucres : plafond a 10 % des calories")
    }

    @Test
    fun `le controle de coherence energetique retombe a un kcal pres`() {
        // 576 + 630 + 70 + 1 248 = 2 524 : 1 kcal d'arrondi.
        val plan = calculate(HOMME, REFERENCE)

        assertEquals(2_524.0, plan.goal.macroEnergy, TOLERANCE)
        assertTrue(
            abs(plan.energyGap) <= ARRONDI_MAXIMAL,
            "ecart de ${plan.energyGap} kcal entre la somme des macros et l objectif",
        )
    }

    @Test
    fun `les fibres sont deduites du solde et non ajoutees par-dessus`() {
        // Sans deduire les fibres, les glucides feraient deborder de 70 kcal.
        val plan = calculate(HOMME, REFERENCE)

        assertEquals(312.0, plan.goal.carbs, TOLERANCE)
        assertTrue(plan.goal.macroEnergy <= plan.goal.kcal, "la repartition depasse le budget calorique")
    }

    @Test
    fun `le rythme annonce est celui que l objectif produit vraiment`() {
        // Le rythme apres garde-fous : -338 kcal/jour, soit 0,31 kg/semaine.
        val plan = calculate(HOMME, REFERENCE)

        assertEquals(-0.31, plan.weeklyWeightChangeKg, RYTHME_TOLERANCE)
    }

    @Test
    fun `un rythme borne suit le budget retenu et non l echeance demandee`() {
        // 8 kg en 30 jours : les garde-fous ramenent a 716 kcal, et l'apercu le dit.
        val presse = REFERENCE.copy(targetDate = AUJOURD_HUI.plusDays(30))

        val plan = calculate(HOMME, presse)

        assertTrue(plan.capped)
        assertEquals(-0.65, plan.weeklyWeightChangeKg, RYTHME_TOLERANCE)
    }

    @Test
    fun `un maintien ne fait bouger le poids d aucun gramme`() {
        val plan = calculate(HOMME, GoalRequest(GoalStrategy.MAINTAIN, currentWeightKg = POIDS_ACTUEL))

        assertEquals(0.0, plan.weeklyWeightChangeKg, RYTHME_TOLERANCE)
    }

    /**
     * Perdre vers un poids plus haut ne calcule pas de prise : l'écran refuse, le calcul
     * est le filet.
     */
    @Test
    fun `perdre vers un poids plus haut ne calcule pas une prise`() {
        val plan = calculate(HOMME, REFERENCE.copy(targetWeightKg = 95.0))

        assertEquals(0.0, plan.weeklyWeightChangeKg, RYTHME_TOLERANCE)
        assertFalse(plan.capped, "un ecart nul n'a rien a borner")
    }

    @Test
    fun `une echeance deja la ne calcule aucun ecart`() {
        // Aujourd'hui ou hier : il ne reste aucun jour pour repartir l'ecart.
        listOf(AUJOURD_HUI, AUJOURD_HUI.minusDays(1)).forEach { date ->
            val plan = calculate(HOMME, REFERENCE.copy(targetDate = date))

            assertEquals(0.0, plan.weeklyWeightChangeKg, RYTHME_TOLERANCE)
            assertFalse(plan.capped)
        }
    }

    @Test
    fun `prendre vers un poids plus bas ne calcule pas une perte`() {
        val plan = calculate(HOMME, REFERENCE.copy(strategy = GoalStrategy.GAIN))

        assertEquals(0.0, plan.weeklyWeightChangeKg, RYTHME_TOLERANCE)
    }

    /**
     * Une dépense sous le plancher (954 kcal) reste l'objectif, et le plan nomme le
     * plancher qui a tout retenu.
     */
    @Test
    fun `sous le plancher, une perte reste a la depense et le dit`() {
        val petite = UserProfile(
            birthDate = LocalDate.of(1946, 3, 4),
            sex = Sex.FEMALE,
            heightCm = 145.0,
            activity = Activity(WorkActivity.DESK),
        )
        val perte = GoalRequest(
            strategy = GoalStrategy.LOSE,
            currentWeightKg = 45.0,
            targetWeightKg = 42.0,
            targetDate = AUJOURD_HUI.plusDays(182),
        )

        val plan = calculate(petite, perte)

        assertEquals(1_200.0, plan.withholdingFloorKcal)
        assertEquals(954.0, plan.goal.kcal, "la depense, et non le plancher")
        assertNull(plan.reachableOn, "aucun rythme n'atteint ce poids sans passer sous le plancher")
    }

    @Test
    fun `les sucres ne sont pas comptes en plus des glucides`() {
        // Les sucres sont inclus dans les glucides.
        val plan = calculate(HOMME, REFERENCE)

        assertTrue(plan.goal.sugars < plan.goal.carbs, "les sucres sont une part des glucides")
    }

    private companion object {
        val AUJOURD_HUI: LocalDate = LocalDate.of(2026, 8, 10)

        const val POIDS_ACTUEL = 88.0
        const val POIDS_CIBLE = 80.0

        /** Homme, 35 ans, 182 cm, sport 3 à 5 fois par semaine. */
        val HOMME = UserProfile(
            birthDate = LocalDate.of(1991, 3, 4),
            sex = Sex.MALE,
            heightCm = 182.0,
            activity = Activity(WorkActivity.ON_FEET, WeeklySessions(3)),
        )

        /** 88 → 80 kg en 6 mois, soit 182 jours. */
        val REFERENCE = GoalRequest(
            strategy = GoalStrategy.LOSE,
            currentWeightKg = POIDS_ACTUEL,
            targetWeightKg = POIDS_CIBLE,
            targetDate = AUJOURD_HUI.plusDays(182),
        )

        const val TOLERANCE = 0.01

        /** « Quelques kcal, jamais davantage » — docs/nutrition.md dit l'arrondi, pas plus. */
        const val ARRONDI_MAXIMAL = 4.0

        /** Le rythme s'affiche à deux décimales : il se vérifie à la même précision. */
        const val RYTHME_TOLERANCE = 0.01
    }
}
