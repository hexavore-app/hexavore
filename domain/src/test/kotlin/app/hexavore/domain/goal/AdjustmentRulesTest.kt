package app.hexavore.domain.goal

import app.hexavore.domain.profile.WeightEntry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * Les trois règles de l'adaptation, éprouvées directement : le cas d'usage lit déjà un
 * journal borné et ne peut pas mettre la fenêtre d'adhérence en défaut.
 */
class AdjustmentRulesTest {
    // --- L'adherence ------------------------------------------------------------

    @Test
    fun `dix des quatorze derniers jours suffisent`() {
        assertTrue(jours(0..9).adherentOn(AUJOURD_HUI))
    }

    @Test
    fun `neuf ne suffisent pas`() {
        assertFalse(jours(0..8).adherentOn(AUJOURD_HUI))
    }

    @Test
    fun `un jour plus vieux que la fenetre ne compte pas`() {
        // Sans la borne, trente jours notes l'an dernier rendraient assidu aujourd'hui.
        val journal = jours(0..8) + jours(30..39)

        assertFalse(journal.adherentOn(AUJOURD_HUI))
    }

    @Test
    fun `le quatorzieme jour compte encore`() {
        // La fenetre couvre J-13 .. J : quatorze jours, bornes comprises.
        val journal = jours(0..8) + setOf(AUJOURD_HUI.minusDays(13))

        assertTrue(journal.adherentOn(AUJOURD_HUI))
    }

    @Test
    fun `le quinzieme jour ne compte plus`() {
        val journal = jours(0..8) + setOf(AUJOURD_HUI.minusDays(14))

        assertFalse(journal.adherentOn(AUJOURD_HUI))
    }

    @Test
    fun `un jour apres celui qu'on juge ne compte pas`() {
        val journal = jours(0..8) + setOf(AUJOURD_HUI.plusDays(1))

        assertFalse(journal.adherentOn(AUJOURD_HUI))
    }

    // --- La correction ------------------------------------------------------------

    @Test
    fun `un ecart d un kilo par semaine vaut onze cents kilocalories, bornees`() {
        // 1 × 7700 / 7 = 1100, ramene a 150.
        assertEquals(MAX_ADJUSTMENT_KCAL, correctionKcal(1.0), TOLERANCE)
        assertEquals(-MAX_ADJUSTMENT_KCAL, correctionKcal(-1.0), TOLERANCE)
    }

    @Test
    fun `un petit ecart passe sous la borne`() {
        // 0,1 × 7700 / 7 = 110, en deca de la borne : la correction n'est pas rabotee.
        assertEquals(110.0, correctionKcal(0.1), TOLERANCE)
    }

    // --- La persistance -------------------------------------------------------------

    @Test
    fun `sans deuxieme fenetre, il n y a pas de persistance`() {
        // La persistance compare deux pentes, donc trois semaines de pesees.
        assertNull(pesees(perteHebdoKg = listOf(0.2, 0.2)).persistentGap(RYTHME_VISE, AUJOURD_HUI))
    }

    @Test
    fun `un ecart sous le seuil ne persiste pas`() {
        // 0,14 d'ecart, sous les 0,15. Le seuil exact ne se teste pas : ce serait tester
        // l'arithmetique flottante.
        val journal = pesees(perteHebdoKg = listOf(0.36, 0.36, 0.36))

        assertNull(journal.persistentGap(RYTHME_VISE, AUJOURD_HUI))
    }

    @Test
    fun `l ecart rendu est celui de la semaine en cours`() {
        // Le plus recent pilote la correction.
        val journal = pesees(perteHebdoKg = listOf(0.1, 0.1, 0.2))

        assertEquals(-0.3, journal.persistentGap(RYTHME_VISE, AUJOURD_HUI)!!, TOLERANCE)
    }

    private fun jours(offsets: IntRange) = offsets.map { AUJOURD_HUI.minusDays(it.toLong()) }.toSet()

    /** Trois pesées par semaine, au poids qu'impose la perte demandée. */
    private fun pesees(perteHebdoKg: List<Double>): List<WeightEntry> {
        var poids = DEPART_KG
        return perteHebdoKg.flatMapIndexed { semaine, perte ->
            poids -= perte
            val fin = AUJOURD_HUI.minusDays(((perteHebdoKg.size - 1 - semaine) * SEMAINE).toLong())
            (0 until PESEES_PAR_SEMAINE).map { WeightEntry(fin.minusDays(it.toLong()), poids) }
        }
    }

    private companion object {
        val AUJOURD_HUI: LocalDate = LocalDate.of(2026, 8, 22)
        const val SEMAINE = 7
        const val PESEES_PAR_SEMAINE = 3
        const val DEPART_KG = 90.0

        /** Un demi-kilo perdu par semaine, comme le cap du décor de la tranche. */
        const val RYTHME_VISE = -0.5
        const val TOLERANCE = 1e-9
    }
}
