package app.hexavore.domain.diary

import app.hexavore.domain.nutrition.NutrientValues
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Une ligne vierge, une ligne commencee, une ligne qu'on peut enregistrer. */
internal class DraftLineStateTest {
    private val complete = DraftLine(
        id = DraftLineId("ligne"),
        name = "Riz",
        quantity = 100.0,
        values = NutrientValues(kcal = 130.0),
    )

    @Test
    fun `un nom, une quantite et une energie suffisent a enregistrer`() {
        assertTrue(complete.complete)
    }

    @Test
    fun `une quantite nulle ne s'enregistre pas`() {
        assertFalse(complete.copy(quantity = 0.0).complete)
        assertFalse(complete.copy(quantity = null).complete)
    }

    @Test
    fun `une ligne qu'on vient d'ajouter est vierge`() {
        assertTrue(DraftLine.blank(DraftLineId("nouvelle")).blank)
    }

    @Test
    fun `un nom, une quantite ou une valeur, et la ligne n'est plus vierge`() {
        val blank = DraftLine.blank(DraftLineId("nouvelle"))

        assertFalse(blank.copy(name = "Riz").blank)
        assertFalse(blank.copy(quantity = 50.0).blank)
        assertFalse(blank.copy(values = NutrientValues(fiber = 1.0)).blank)
    }
}
