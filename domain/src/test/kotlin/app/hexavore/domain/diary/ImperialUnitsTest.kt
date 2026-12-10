package app.hexavore.domain.diary

import app.hexavore.domain.profile.UnitSystem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * L'once est une **unité de saisie**, pas une conversion d'affichage : ce qui est tapé est
 * enregistré et ne dérive pas.
 */
class ImperialUnitsTest {
    @Test
    fun `une once pese la definition legale`() {
        assertEquals(28.349523125, QuantityUnit.Ounce.gramsPerUnit, TOLERANCE)
    }

    @Test
    fun `une once liquide est celle des Etats-Unis`() {
        // L'once liquide americaine, pas celle du Royaume-Uni (28,4 ml).
        assertEquals(29.5735295625, QuantityUnit.FluidOunce.gramsPerUnit, TOLERANCE)
    }

    @Test
    fun `chaque systeme propose sa paire, et rien de l autre`() {
        assertEquals(listOf("g", "ml"), QuantityUnit.universal(UnitSystem.METRIC).map { it.code })
        assertEquals(listOf("oz", "fl oz"), QuantityUnit.universal(UnitSystem.IMPERIAL).map { it.code })
    }

    @Test
    fun `une once enregistree se relit comme une once`() {
        // « oz » reste l'once, pas une portion nommee.
        assertEquals(QuantityUnit.Ounce, QuantityUnit.of("oz", grams = 56.7, quantity = 2.0))
        assertEquals(QuantityUnit.FluidOunce, QuantityUnit.of("fl oz", grams = 59.15, quantity = 2.0))
    }

    @Test
    fun `un plat note en grammes garde ses grammes apres la bascule`() {
        // En imperial, une ligne en grammes garde son unite.
        val ligne = DraftLine.blank(DraftLineId("l1")).measured(150.0, QuantityUnit.Gram)

        val proposees = ligne.units(UnitSystem.IMPERIAL).map { it.code }

        assertEquals(listOf("oz", "fl oz", "g"), proposees)
        assertTrue("g" in proposees, "sinon l ecran ne pourrait pas montrer comme choisie l unite de la ligne")
    }

    @Test
    fun `les portions de la fiche restent proposees dans les deux systemes`() {
        // Une portion ne depend d'aucun systeme.
        val ligne = DraftLine.blank(DraftLineId("l1")).copy(servings = listOf(QuantityUnit.Serving("1 tranche", 33.0)))

        assertTrue("1 tranche" in ligne.units(UnitSystem.METRIC).map { it.code })
        assertTrue("1 tranche" in ligne.units(UnitSystem.IMPERIAL).map { it.code })
    }

    private companion object {
        const val TOLERANCE = 0.000001
    }
}
