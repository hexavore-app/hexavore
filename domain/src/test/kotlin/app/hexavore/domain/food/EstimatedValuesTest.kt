package app.hexavore.domain.food

import app.hexavore.domain.diary.DraftLine
import app.hexavore.domain.diary.DraftLineId
import app.hexavore.domain.diary.QuantityUnit
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.NutrientValues
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** La provenance d'une valeur, portée valeur par valeur jusqu'à la ligne de saisie. */
class EstimatedValuesTest {
    @Test
    fun `une ligne herite de la provenance de sa fiche`() {
        val ligne = DraftLine.of(DraftLineId("l1"), CAPRES)

        assertEquals(setOf(Macro.CALORIES), ligne.estimated)
    }

    @Test
    fun `une fiche entierement mesuree ne marque rien`() {
        // Le cas courant : la plupart des fiches n'ont aucun trou.
        assertTrue(DraftLine.of(DraftLineId("l1"), CAROTTE).estimated.isEmpty())
    }

    @Test
    fun `une valeur estimee pour cent grammes reste estimee pour cent-cinquante`() {
        // La regle de trois ne fait pas d'une supposition une mesure.
        val ligne = DraftLine.of(DraftLineId("l1"), CAPRES).measured(150.0, QuantityUnit.Gram)

        assertEquals(setOf(Macro.CALORIES), ligne.estimated)
        assertEquals(58.5, ligne.values.kcal!!, TOLERANCE)
    }

    @Test
    fun `corriger une valeur efface sa marque`() {
        // Corrigee a la main, la valeur n'est plus estimee.
        val ligne = DraftLine.of(DraftLineId("l1"), CAPRES).corrected(Macro.CALORIES, 45.0)

        assertTrue(ligne.estimated.isEmpty())
        assertEquals(setOf(Macro.CALORIES), ligne.edited, "et elle est desormais tenue pour saisie")
    }

    @Test
    fun `corriger une valeur n efface pas la marque des autres`() {
        // Corriger un trou ne dit rien des autres.
        val ligne = DraftLine.of(DraftLineId("l1"), SANS_RIEN).corrected(Macro.CALORIES, 45.0)

        assertEquals(Macro.entries.toSet() - Macro.CALORIES, ligne.estimated)
    }

    @Test
    fun `l originale l emporte toujours sur la completion`() {
        // La marque suit ce qui s'affiche : une energie publiee n'est jamais marquee.
        val ligne = DraftLine.of(DraftLineId("l1"), CAROTTE)

        assertEquals(30.2, ligne.values.kcal!!, TOLERANCE)
        assertTrue(Macro.CALORIES !in ligne.estimated)
    }

    private companion object {
        const val TOLERANCE = 1e-9

        /** L'énergie devinée, les macros publiées : le cas type d'une fiche comblée. */
        val CAPRES = Food(
            id = FoodId("f-capres"),
            source = FoodSource.CIQUAL,
            sourceRef = "11040",
            name = "Câpres, au vinaigre",
            per100g = NutrientValues(kcal = 39.0, protein = 2.18, carbs = 3.5, fat = 0.86, fiber = 3.6),
            estimated = setOf(Macro.CALORIES),
        )

        val CAROTTE = Food(
            id = FoodId("f-carotte"),
            source = FoodSource.CIQUAL,
            sourceRef = "20009",
            name = "Carotte, crue",
            per100g = NutrientValues(kcal = 30.2, protein = 0.78, carbs = 5.16, fat = 0.25, fiber = 2.9),
        )

        /** Les six devinées : le cas qui montre qu'une correction n'en efface qu'une. */
        val SANS_RIEN = Food(
            id = FoodId("f-inconnu"),
            source = FoodSource.CIQUAL,
            sourceRef = "00001",
            name = "Aliment sans aucune teneur mesuree",
            per100g = NutrientValues(kcal = 1.0, protein = 1.0, carbs = 1.0, sugars = 1.0, fat = 1.0, fiber = 1.0),
            estimated = Macro.entries.toSet(),
        )
    }
}
