package app.hexavore.feature.entry

import app.hexavore.domain.diary.DraftLineId
import app.hexavore.domain.diary.QuantityUnit
import app.hexavore.domain.diary.Suggestion
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodSource
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.NutrientValues
import app.hexavore.domain.resolution.MatchVerdict
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Locale

/**
 * La frontière entre le texte des champs et les nombres du domaine : un champ vide reste
 * inconnu, jamais zéro.
 */
class EntryFormTest {
    @Test
    fun `un champ de macro laisse vide veut dire inconnu et non zero`() {
        val line = ligne(kcal = "195", protein = "4", fiber = "")

        val values = line.toDraftLine().values

        assertEquals(4.0, values.protein)
        assertNull(values.fiber, "un champ vide n'est pas zero gramme de fibres")
    }

    @Test
    fun `sans energie la ligne n est pas enregistrable, mais garde ce qu on sait d elle`() {
        // Sans energie, la ligne n'est pas enregistrable, et garde ses autres valeurs.
        val line = ligne(kcal = "", protein = "4")

        assertNull(line.toDraftLine().values.kcal)
        assertEquals(4.0, line.toDraftLine().values.protein)
        assertFalse(line.toDraftLine().complete)
    }

    @Test
    fun `la virgule decimale est acceptee comme le point`() {
        // La virgule decimale.
        assertEquals(12.5, ligne(quantity = "12,5").toDraftLine().quantity)
        assertEquals(12.5, ligne(quantity = "12.5").toDraftLine().quantity)
    }

    @Test
    fun `une ligne complete est enregistrable`() {
        assertTrue(ligne().toDraftLine().complete)
    }

    @Test
    fun `une quantite nulle ne suffit pas`() {
        // Zero gramme de riz n'est pas un repas, c'est une ligne oubliee.
        assertFalse(ligne(quantity = "0").toDraftLine().complete)
    }

    @Test
    fun `un nom fait de blancs ne suffit pas`() {
        assertFalse(ligne(name = "   ").toDraftLine().complete)
    }

    @Test
    fun `une valeur entiere se relit sans decimale`() {
        // « 150 », pas « 150.0 ».
        val relu = EntryFormLine.of(ligne(quantity = "150").toDraftLine())

        assertEquals("150", relu.quantity)
    }

    @Test
    fun `une valeur decimale garde sa decimale a la relecture, avec le separateur de la langue`() {
        // « 12.5 » en francais etait un `toString()`.
        assertEquals("12,5", enLangue(Locale.FRENCH) { relue("12,5") })
        assertEquals("12.5", enLangue(Locale.ENGLISH) { relue("12,5") })
    }

    @Test
    fun `une demi-portion se relit sans arrondi`() {
        assertEquals("0,25", enLangue(Locale.FRENCH) { relue("0,25") })
    }

    @Test
    fun `une portion nommee survit a l aller-retour`() {
        // Le poids voyage avec la portion.
        val portion = QuantityUnit.Serving("1 tranche", gramsPerUnit = 30.0)
        val relu = EntryFormLine.of(ligne(unit = portion, quantity = "2").toDraftLine())

        assertEquals(portion, relu.unit)
    }

    @Test
    fun `ce qui manque a une ligne se nomme, dans l ordre de l ecran`() {
        // Le premier manque, dans l'ordre de l'ecran.
        assertEquals(MissingField.NAME, ligne(name = "").missing)
        assertEquals(MissingField.QUANTITY, ligne(quantity = "").missing)
        assertEquals(MissingField.CALORIES, ligne(kcal = "").missing)
        assertNull(ligne().missing, "une ligne complete ne manque de rien")
    }

    @Test
    fun `une quantite nulle manque autant qu une quantite absente`() {
        // Zero gramme n'est pas une saisie.
        assertEquals(MissingField.QUANTITY, ligne(quantity = "0").missing)
    }

    @Test
    fun `une unite choisie survit a l aller-retour`() {
        val relu = EntryFormLine.of(ligne(unit = QuantityUnit.Millilitre).toDraftLine())

        assertEquals(QuantityUnit.Millilitre, relu.unit)
    }

    @Test
    fun `choisir une alternative garde la quantite et abandonne la proposition`() {
        // La quantite reste, la suggestion tombe.
        val line = ligne(quantity = "180").copy(
            suggestion = Suggestion(
                confidence = 0.9f,
                verdict = MatchVerdict.REVIEW,
                alternatives = listOf(RIZ_COMPLET),
                estimated = true,
            ),
        )

        val chosen = line.apply(LineEdit.Substitute(RIZ_COMPLET))

        assertEquals("Riz complet cuit", chosen.name)
        assertEquals("180", chosen.quantity)
        assertEquals(QuantityUnit.Gram, chosen.unit)
        // 111 kcal pour 100 g, ramenes a 180 g : les valeurs suivent la fiche choisie.
        assertEquals("200", chosen.macros[Macro.CALORIES])
        assertNull(chosen.suggestion, "la ligne est desormais un choix, pas une proposition")
    }

    @Test
    fun `choisir une alternative fait revivre toute la ligne`() {
        // Changer d'aliment reconstruit toute la ligne.
        val line = ligne(quantity = "180")

        val chosen = line.apply(LineEdit.Substitute(RIZ_COMPLET))

        assertEquals(line.substitutions + 1, chosen.substitutions)
    }

    @Test
    fun `taper une quantite ne fait pas revivre le nom`() {
        // Un recalcul ne reconstruit pas le champ de quantite.
        val line = ligne(quantity = "180")

        val remesuree = line.apply(LineEdit.Quantity("200"))

        assertEquals(line.substitutions, remesuree.substitutions)
    }

    @Test
    fun `choisir une alternative fait revivre les champs`() {
        // Un recalcul reconstruit les valeurs.
        val line = ligne(quantity = "180")

        assertEquals(line.revision + 1, line.apply(LineEdit.Substitute(RIZ_COMPLET)).revision)
    }

    /** La quantité d'une ligne telle qu'un champ la relit, une fois passée par le brouillon. */
    private fun relue(quantite: String): String = EntryFormLine.of(ligne(quantity = quantite).toDraftLine()).quantity

    private fun ligne(
        name: String = "Riz",
        quantity: String = "150",
        unit: QuantityUnit = QuantityUnit.Gram,
        kcal: String = "195",
        protein: String = "4",
        fiber: String = "1,2",
    ) = EntryFormLine(
        id = DraftLineId("l1"),
        name = name,
        quantity = quantity,
        unit = unit,
        macros = mapOf(
            Macro.CALORIES to kcal,
            Macro.PROTEIN to protein,
            Macro.FIBER to fiber,
        ),
    )

    private companion object {
        val RIZ_COMPLET = Food(
            id = FoodId("f-riz-complet"),
            source = FoodSource.CIQUAL,
            name = "Riz complet cuit",
            per100g = NutrientValues(kcal = 111.0),
        )
    }
}

/** La langue de l'application, le temps d'un bloc : c'est elle que suit le texte d'un champ. */
private fun <T> enLangue(locale: Locale, block: () -> T): T {
    val avant = Locale.getDefault()
    Locale.setDefault(locale)
    try {
        return block()
    } finally {
        Locale.setDefault(avant)
    }
}
