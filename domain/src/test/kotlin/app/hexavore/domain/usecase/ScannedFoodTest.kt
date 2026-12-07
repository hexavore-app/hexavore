package app.hexavore.domain.usecase

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryBarcodeLookup
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryFavoriteDishes
import app.hexavore.core.testing.InMemoryFoodCatalog
import app.hexavore.core.testing.InMemorySelectedDay
import app.hexavore.core.testing.SequentialIdGenerator
import app.hexavore.domain.ai.InMemoryPendingProposal
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.food.Barcode
import app.hexavore.domain.food.CustomFoodDraft
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodSource
import app.hexavore.domain.nutrition.NutrientValues
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant

/**
 * Les deux issues d'un scan : le produit existe, ou il se crée à la main en gardant son
 * code-barres.
 */
class ScannedFoodTest {
    @Test
    fun `un aliment cree apres un scan infructueux se retrouve par son code-barres`() = runTest {
        // Cree a la main, retrouve au scan suivant hors ligne.
        val catalogue = InMemoryFoodCatalog()
        val save = SaveCustomFood(catalogue, SequentialIdGenerator())

        val id = save(CustomFoodDraft(name = "Pain de mamie", per100g = NutrientValues(kcal = 250.0), barcode = CODE))

        val retrouve = InMemoryBarcodeLookup(catalogue).byBarcode(CODE)
        assertNotNull(retrouve, "l aliment cree n est pas scannable")
        assertEquals(id, retrouve?.id)
        assertEquals(FoodSource.CUSTOM, retrouve?.source)
    }

    @Test
    fun `un aliment cree sans scan n a aucune reference`() = runTest {
        // Sans code-barres, `null`, et plusieurs fiches personnelles cohabitent.
        val catalogue = InMemoryFoodCatalog()
        val save = SaveCustomFood(catalogue, SequentialIdGenerator())

        val id = save(CustomFoodDraft(name = "Pates de mamie", per100g = NutrientValues(kcal = 350.0)))

        assertNull(catalogue.byId(id)?.sourceRef)
    }

    @Test
    fun `un produit scanne ouvre un brouillon marque code-barres`() = runTest {
        // Un plat scanne reste `BARCODE`.
        val catalogue = InMemoryFoodCatalog(initial = listOf(JUS))

        val brouillon = openDraft(catalogue)(DraftOrigin.Scanned(JUS.id))

        assertEquals(EntrySource.BARCODE, brouillon?.source)
        assertEquals(JUS.name, brouillon?.lines?.single()?.name)
    }

    @Test
    fun `un produit scanne qui a disparu n ouvre rien`() = runTest {
        // Fiche disparue : pas de brouillon de scan.
        val brouillon = openDraft(InMemoryFoodCatalog())(DraftOrigin.Scanned(FoodId("partie")))

        assertNull(brouillon)
    }

    @Test
    fun `une saisie neuve reste marquee saisie manuelle`() = runTest {
        // Meme charge, deux sources.
        val catalogue = InMemoryFoodCatalog(initial = listOf(JUS))

        val brouillon = openDraft(catalogue)(DraftOrigin.New(JUS.id))

        assertEquals(EntrySource.MANUAL, brouillon?.source)
    }

    // --- Decor -------------------------------------------------------------------

    private fun openDraft(catalogue: InMemoryFoodCatalog): OpenDraft {
        val ids = SequentialIdGenerator()
        val clock = FixedClock(MAINTENANT)
        val create = CreateDraft(clock, ids, InMemorySelectedDay(clock.today()))
        return OpenDraft(
            dishes = GetDishDraft(InMemoryDiaryRepository(), ids, clock),
            favorites = GetFavoriteDraft(InMemoryFavoriteDishes(), catalogue, create, ids),
            create = create,
            foods = catalogue,
            pending = InMemoryPendingProposal(),
        )
    }

    private companion object {
        val CODE: Barcode = requireNotNull(Barcode.of("5449000000996"))
        val MAINTENANT: Instant = Instant.parse("2026-08-12T09:00:00Z")

        val JUS = Food(
            id = FoodId("f-jus"),
            source = FoodSource.OFF,
            sourceRef = CODE.value,
            name = "Boisson gazeuse",
            per100g = NutrientValues(kcal = 42.0),
            defaultServingG = 330.0,
            isLiquid = true,
        )
    }
}
