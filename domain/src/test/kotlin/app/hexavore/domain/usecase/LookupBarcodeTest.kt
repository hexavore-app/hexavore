package app.hexavore.domain.usecase

import app.hexavore.core.testing.InMemoryBarcodeLookup
import app.hexavore.core.testing.InMemoryFoodCatalog
import app.hexavore.domain.food.Barcode
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodSource
import app.hexavore.domain.food.ProductLookup
import app.hexavore.domain.food.ProductSource
import app.hexavore.domain.nutrition.NutrientValues
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

/**
 * Catalogue d'abord, réseau ensuite : c'est l'ordre qui rend le second scan instantané et
 * hors ligne.
 */
class LookupBarcodeTest {
    @Test
    fun `un produit deja en cache ne fait aucun appel reseau`() = runTest {
        // La source distante refuse tout : si elle est consultee, le cas tombe.
        val catalogue = InMemoryFoodCatalog(initial = listOf(JUS_EN_CACHE))
        val reseau = SourceComptee(ProductLookup.Unreachable)

        val trouve = lookup(catalogue, reseau)(CODE)

        assertEquals(JUS_EN_CACHE.id, (trouve as ProductLookup.Found).food.id)
        assertEquals(0, reseau.appels, "le reseau a ete interroge alors que la fiche etait la")
    }

    @Test
    fun `un produit inconnu du catalogue est recupere puis mis en cache`() = runTest {
        val catalogue = InMemoryFoodCatalog()
        val reseau = SourceComptee(ProductLookup.Found(JUS_PUBLIE))

        val trouve = lookup(catalogue, reseau)(CODE)

        assertTrue(trouve is ProductLookup.Found)
        assertNotNull(InMemoryBarcodeLookup(catalogue).byBarcode(CODE), "la fiche n a pas ete versee au catalogue")
    }

    @Test
    fun `le second scan du meme produit ne repasse pas par le reseau`() = runTest {
        // Deux scans du meme produit : le second ne doit pas toucher le reseau.
        val catalogue = InMemoryFoodCatalog()
        val reseau = SourceComptee(ProductLookup.Found(JUS_PUBLIE))
        val lookup = lookup(catalogue, reseau)

        lookup(CODE)
        lookup(CODE)

        assertEquals(1, reseau.appels, "le produit a ete redemande au service")
    }

    @Test
    fun `la date de recuperation traverse la mise en cache`() = runTest {
        // La date de recuperation survit a l'ecriture.
        val catalogue = InMemoryFoodCatalog()

        lookup(catalogue, SourceComptee(ProductLookup.Found(JUS_PUBLIE)))(CODE)

        assertEquals(RECUPERE_LE, InMemoryBarcodeLookup(catalogue).byBarcode(CODE)?.fetchedAt)
    }

    @Test
    fun `un produit scanne n entre pas dans les recents`() = runTest {
        // Scanne n'est pas mange : rien dans « Recents ».
        val catalogue = InMemoryFoodCatalog()

        lookup(catalogue, SourceComptee(ProductLookup.Found(JUS_PUBLIE)))(CODE)

        assertNull(InMemoryBarcodeLookup(catalogue).byBarcode(CODE)?.lastUsedAt, "le scan a compte comme un usage")
    }

    @Test
    fun `la fiche rendue est celle du catalogue, avec son identifiant definitif`() = runTest {
        // La fiche rendue porte l'identifiant range, pas le provisoire.
        val catalogue = InMemoryFoodCatalog()
        val lookup = lookup(catalogue, SourceComptee(ProductLookup.Found(JUS_PUBLIE)))

        val rendue = (lookup(CODE) as ProductLookup.Found).food

        assertEquals(rendue.id, catalogue.byId(rendue.id)?.id)
    }

    @Test
    fun `un code que le service ne connait pas reste inconnu, et rien n est ecrit`() = runTest {
        val catalogue = InMemoryFoodCatalog()

        val trouve = lookup(catalogue, SourceComptee(ProductLookup.Unknown))(CODE)

        assertEquals(ProductLookup.Unknown, trouve)
        assertTrue(catalogue.all.isEmpty(), "une fiche a ete inventee pour un produit absent")
    }

    @Test
    fun `un service injoignable se distingue d un produit absent`() = runTest {
        // « Introuvable » et « injoignable » ne se confondent pas.
        val catalogue = InMemoryFoodCatalog()

        val trouve = lookup(catalogue, SourceComptee(ProductLookup.Unreachable))(CODE)

        assertEquals(ProductLookup.Unreachable, trouve)
        assertTrue(catalogue.all.isEmpty())
    }

    // --- Decor -------------------------------------------------------------------

    private fun lookup(catalogue: InMemoryFoodCatalog, reseau: ProductSource) = LookupBarcode(
        catalogue = InMemoryBarcodeLookup(catalogue),
        products = reseau,
        store = catalogue,
    )

    /** Une source distante qui compte combien de fois on l'a dérangée. */
    private class SourceComptee(private val reponse: ProductLookup) : ProductSource {
        var appels = 0
            private set

        override suspend fun byBarcode(code: Barcode): ProductLookup {
            appels++
            return reponse
        }
    }

    private companion object {
        val CODE: Barcode = requireNotNull(Barcode.of("5449000000996"))
        val RECUPERE_LE: Instant = Instant.parse("2026-08-12T09:00:00Z")

        /** Telle que le service la publie : identifiant provisoire, date de récupération posée. */
        val JUS_PUBLIE = Food(
            id = FoodId("provisoire"),
            source = FoodSource.OFF,
            sourceRef = CODE.value,
            name = "Boisson gazeuse",
            per100g = NutrientValues(kcal = 42.0),
            isLiquid = true,
            fetchedAt = RECUPERE_LE,
        )

        val JUS_EN_CACHE = JUS_PUBLIE.copy(id = FoodId("f-jus"))
    }
}
