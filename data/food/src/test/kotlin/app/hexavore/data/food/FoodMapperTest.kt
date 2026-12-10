package app.hexavore.data.food

import app.hexavore.core.database.ciqual.CiqualAnnotations
import app.hexavore.core.database.ciqual.CiqualEstimates
import app.hexavore.core.database.ciqual.CiqualFoodRow
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodSource
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.nutrition.NutrientValues
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La mesure l'emporte sur la complétion, sur une ligne construite : la base livrée ne peut
 * pas porter les deux pour une teneur, donc aucun test parti d'elle ne l'éprouve.
 */
class FoodMapperTest {
    @Test
    fun `la mesure l emporte sur la completion quand les deux existent`() {
        val food = ligne(kcal = 54.0, kcalEstimee = 900.0).toDomain(FoodId("f"), emptyList())

        assertEquals(54.0, food.per100g.kcal)
    }

    @Test
    fun `une teneur mesuree n est pas marquee, meme si une completion dort a cote`() {
        val food = ligne(kcal = 54.0, kcalEstimee = 900.0).toDomain(FoodId("f"), emptyList())

        assertTrue("la marque suit ce qui s affiche, pas ce qui est stocke", food.estimated.isEmpty())
    }

    @Test
    fun `une teneur absente prend la completion, et se marque`() {
        val food = ligne(kcal = null, kcalEstimee = 39.0).toDomain(FoodId("f"), emptyList())

        assertEquals(39.0, food.per100g.kcal)
        assertEquals(setOf(Macro.CALORIES), food.estimated)
    }

    @Test
    fun `une teneur absente sans completion le reste`() {
        // Inconnu n'est pas zero, et une absence de complétion n'en fabrique pas une.
        val food = ligne(kcal = null, kcalEstimee = null).toDomain(FoodId("f"), emptyList())

        assertEquals(null, food.per100g.kcal)
        assertTrue(food.estimated.isEmpty())
    }

    @Test
    fun `une teneur mesuree a zero l emporte sur une completion`() {
        // Zero est une mesure.
        val food = ligne(kcal = 0.0, kcalEstimee = 500.0).toDomain(FoodId("f"), emptyList())

        assertEquals(0.0, food.per100g.kcal)
        assertTrue(food.estimated.isEmpty())
    }

    @Test
    fun `seule la teneur completee est marquee, pas les cinq autres`() {
        val food = ligne(kcal = null, kcalEstimee = 39.0).toDomain(FoodId("f"), emptyList())

        assertEquals(setOf(Macro.CALORIES), food.estimated)
        assertEquals(2.18, food.per100g.protein)
    }

    // --- Les noms courants ----------------------------------------------

    @Test
    fun `une ligne de l ANSES porte ses noms courants jusqu a la fiche`() {
        // Les noms courants passent a la lecture d'une fiche non copiee.
        val food = ligne(kcal = 155.0, kcalEstimee = null)
            .copy(commonNames = setOf("riz", "riz blanc"))
            .toDomain(FoodId("f"), emptyList())

        assertEquals(setOf("riz", "riz blanc"), food.commonNames)
    }

    @Test
    fun `une fiche copiee relit ses noms courants dans la reference`() {
        // Et a celle d'une fiche copiee.
        val copie = Food(
            id = FoodId("f"),
            source = FoodSource.CIQUAL,
            sourceRef = "9104",
            name = "Riz blanc, cuit, sans sel ajoute",
            per100g = NutrientValues(kcal = 155.0, protein = 2.7, carbs = 33.0, sugars = 0.1, fat = 0.3, fiber = 0.4),
        ).toEntity(now = 0L)
        val reference = CiqualAnnotations(
            name = "Riz blanc, cuit, sans sel ajoute",
            category = null,
            shortName = null,
            commonNames = setOf("riz"),
        )

        assertEquals(setOf("riz"), copie.toDomain(annotations = reference).commonNames)
        assertTrue("sans reference, aucun nom ne s invente", copie.toDomain().commonNames.isEmpty())
    }

    private fun ligne(kcal: Double?, kcalEstimee: Double?) = CiqualFoodRow(
        code = "11040",
        name = "Capres, au vinaigre",
        shortName = null,
        groupName = null,
        category = null,
        kcal100 = kcal,
        protein100 = 2.18,
        carb100 = 3.5,
        sugar100 = 0.4,
        fat100 = 0.86,
        fiber100 = 3.6,
        saturatedFat100 = null,
        salt100 = null,
        estimated = CiqualEstimates(kcal100 = kcalEstimee),
    )
}
