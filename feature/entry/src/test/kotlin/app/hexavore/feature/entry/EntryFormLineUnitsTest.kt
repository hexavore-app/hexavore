package app.hexavore.feature.entry

import app.hexavore.domain.diary.DraftLineId
import app.hexavore.domain.diary.QuantityUnit
import app.hexavore.domain.profile.UnitSystem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Les unités que le formulaire propose, lues du domaine : une copie de la règle dans
 * l'écran avait laissé « 1 bol » disparaître à la réouverture.
 */
class EntryFormLineUnitsTest {
    @Test
    fun `une ligne tapee a la main ne propose que les grammes et les millilitres`() {
        // Faute de fiche pour dire ce que pese une tranche.
        assertEquals(QuantityUnit.universal(UnitSystem.METRIC), ligne().units(UnitSystem.METRIC))
    }

    @Test
    fun `une ligne propose les portions de sa fiche`() {
        val ligne = ligne(servings = listOf(BOL, TRANCHE))

        assertEquals(QuantityUnit.universal(UnitSystem.METRIC) + listOf(BOL, TRANCHE), ligne.units(UnitSystem.METRIC))
    }

    @Test
    fun `une ligne rouverte propose l unite qu elle porte, sans sa fiche`() {
        // Un plat rouvert porte « 1 bol » sans les portions de sa fiche.
        val ligne = ligne(unit = BOL)

        assertTrue(
            BOL in ligne.units(UnitSystem.METRIC),
            "« ${BOL.code} » doit rester choisissable, or ${ligne.units(UnitSystem.METRIC)}",
        )
    }

    @Test
    fun `l unite portee n apparait pas deux fois`() {
        val ligne = ligne(unit = BOL, servings = listOf(BOL))

        assertEquals(1, ligne.units(UnitSystem.METRIC).count { it.code == BOL.code })
    }

    @Test
    fun `la pastille de l unite portee est allumee`() {
        val ligne = ligne(unit = BOL)

        assertTrue(
            ligne.units(UnitSystem.METRIC).any(ligne::chose),
            "aucune des ${ligne.units(UnitSystem.METRIC).size} pastilles ne s'allume",
        )
    }

    @Test
    fun `une portion qui a change de poids reste la pastille choisie`() {
        // Par code : un bol dont le poids a change reste le meme.
        val ligne = ligne(unit = BOL, servings = listOf(QuantityUnit.Serving(BOL.code, 260.0)))

        assertTrue(ligne.chose(QuantityUnit.Serving(BOL.code, 260.0)))
    }

    @Test
    fun `une autre unite n est pas choisie`() {
        // Une seule pastille allumee.
        val ligne = ligne(unit = BOL)

        assertFalse(ligne.chose(QuantityUnit.Gram))
    }

    private fun ligne(unit: QuantityUnit = QuantityUnit.Gram, servings: List<QuantityUnit.Serving> = emptyList()) =
        EntryFormLine(
            id = DraftLineId("l"),
            name = "Flocons d'avoine",
            quantity = "1",
            unit = unit,
            servings = servings,
        )

    private companion object {
        val BOL = QuantityUnit.Serving("1 bol", 250.0)
        val TRANCHE = QuantityUnit.Serving("1 tranche", 30.0)
    }
}
