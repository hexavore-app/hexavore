package app.hexavore.feature.search

import app.hexavore.core.testing.InMemoryFoodCatalog
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodCategory
import app.hexavore.domain.food.FoodCitations
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodSource
import app.hexavore.domain.food.FoodTrait
import app.hexavore.domain.food.ProductResults
import app.hexavore.domain.food.ProductSearch
import app.hexavore.domain.nutrition.NutrientValues
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** Le seuil de deux caractères et l'anti-rebond de 120 ms, sur le temps simulé. */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    /** Deux réserves, comme le vrai : [BLE] est proposé par la table sans être copié. */
    private val catalogue = InMemoryFoodCatalog(
        initial = listOf(RIZ, RIZ_COMPLET, POMME, PATES_DE_MAMIE),
        reference = listOf(BLE),
    )

    @BeforeEach
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `avant toute frappe, l ecran montre les raccourcis`() = runTest(dispatcher) {
        val viewModel = viewModel()

        assertInstanceOf(SearchUiState.Shortcuts::class.java, viewModel.uiState.value)
    }

    @Test
    fun `un seul caractere ne lance rien`() = runTest(dispatcher) {
        // Un caractere ne cherche rien.
        val viewModel = collecting()

        viewModel.onQueryChange("r")
        advanceUntilIdle()

        assertInstanceOf(SearchUiState.Shortcuts::class.java, viewModel.uiState.value)
    }

    @Test
    fun `deux caracteres suffisent`() = runTest(dispatcher) {
        // Deux caracteres cherchent.
        val viewModel = collecting()

        viewModel.onQueryChange("ri")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertInstanceOf(SearchUiState.Results::class.java, state)
        assertEquals(listOf(RIZ, RIZ_COMPLET), (state as SearchUiState.Results).foods)
    }

    @Test
    fun `la requete attend cent vingt millisecondes`() = runTest(dispatcher) {
        val viewModel = collecting()

        viewModel.onQueryChange("riz")
        advanceTimeBy(BEFORE_DEADLINE)

        assertInstanceOf(SearchUiState.Shortcuts::class.java, viewModel.uiState.value)
    }

    @Test
    fun `une frappe annule la precedente`() = runTest(dispatcher) {
        // L'anti-rebond : une seule recherche pour un mot tape.
        val viewModel = collecting()

        viewModel.onQueryChange("ri")
        advanceTimeBy(BEFORE_DEADLINE)
        viewModel.onQueryChange("riz complet")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(RIZ_COMPLET), (state as SearchUiState.Results).foods)
    }

    @Test
    fun `revenir sous le seuil rend les raccourcis`() = runTest(dispatcher) {
        val viewModel = collecting()
        viewModel.onQueryChange("riz")
        advanceUntilIdle()

        viewModel.onQueryChange("r")
        advanceUntilIdle()

        assertInstanceOf(SearchUiState.Shortcuts::class.java, viewModel.uiState.value)
    }

    @Test
    fun `une recherche sans resultat propose de creer`() = runTest(dispatcher) {
        val viewModel = collecting()

        viewModel.onQueryChange("gratin de mamie")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertInstanceOf(SearchUiState.Empty::class.java, state)
        assertEquals("gratin de mamie", (state as SearchUiState.Empty).query)
    }

    @Test
    fun `un catalogue illisible se dit au lieu de rendre une liste vide`() = runTest(dispatcher) {
        // Rien ne correspond : `Empty`, pas une liste vide.
        val viewModel = collecting()
        catalogue.failure = true

        viewModel.onQueryChange("riz")
        advanceUntilIdle()

        assertInstanceOf(SearchUiState.Error::class.java, viewModel.uiState.value)
    }

    @Test
    fun `choisir un aliment de la table le verse au catalogue`() = runTest(dispatcher) {
        // La fiche choisie est versee au catalogue.
        val viewModel = collecting()
        viewModel.onQueryChange("ble")
        advanceUntilIdle()
        val propose = (viewModel.uiState.value as SearchUiState.Results).foods.single()

        viewModel.onPick(propose)
        advanceUntilIdle()

        assertEquals(propose.id, viewModel.picked.value)
        assertTrue(catalogue.all.any { it.id == propose.id }, "la fiche aurait du entrer au catalogue")
    }

    @Test
    fun `choisir un aliment deja copie rend l identifiant de la fiche existante`() = runTest(dispatcher) {
        // Par (source, source_ref) : choisir deux fois ne recopie pas.
        val viewModel = collecting()

        viewModel.onPick(RIZ.copy(id = FoodId("provisoire")))
        advanceUntilIdle()

        assertEquals(RIZ.id, viewModel.picked.value)
        assertEquals(
            1,
            catalogue.all.count { it.sourceRef == RIZ.sourceRef },
            "la fiche a ete recopiee sous un second identifiant",
        )
    }

    @Test
    fun `supprimer une fiche demande confirmation et dit ce qu elle coute`() = runTest(dispatcher) {
        val viewModel = collecting(citations = FoodCitations { 12 })

        viewModel.onDeleteRequested(RIZ)
        advanceUntilIdle()

        assertEquals(12, viewModel.deletion.value?.usedEntries)
        assertTrue(catalogue.all.any { it.id == RIZ.id }, "rien n'est supprime avant confirmation")
    }

    @Test
    fun `la suppression confirmee retire la fiche`() = runTest(dispatcher) {
        val viewModel = collecting()
        viewModel.onDeleteRequested(RIZ)
        advanceUntilIdle()

        viewModel.onDeleteConfirmed()
        advanceUntilIdle()

        assertTrue(catalogue.all.none { it.id == RIZ.id })
    }

    @Test
    fun `epingler un aliment le fait apparaitre en favori`() = runTest(dispatcher) {
        val viewModel = collecting()

        viewModel.onToggleFavorite(RIZ)
        advanceUntilIdle()

        val state = viewModel.uiState.value as SearchUiState.Shortcuts
        assertEquals(listOf(RIZ.id), state.favorites.map { it.id })
    }

    @Test
    fun `epingler un aliment de la table allume son etoile dans les resultats`() = runTest(dispatcher) {
        // L'etoile s'allume sur une fiche neuve.
        val viewModel = collecting()
        viewModel.onQueryChange("ble")
        advanceUntilIdle()
        val propose = (viewModel.uiState.value as SearchUiState.Results).foods.single()

        viewModel.onToggleFavorite(propose)
        advanceUntilIdle()

        val apres = viewModel.uiState.value as SearchUiState.Results
        assertTrue(apres.foods.single().favorite, "l etoile n a pas suivi dans les resultats")
    }

    @Test
    fun `supprimer une fiche la retire des resultats sans relancer la recherche`() = runTest(dispatcher) {
        // Les resultats suivent le catalogue.
        val viewModel = collecting()
        viewModel.onQueryChange("riz")
        advanceUntilIdle()

        viewModel.onDeleteRequested(RIZ)
        advanceUntilIdle()
        viewModel.onDeleteConfirmed()
        advanceUntilIdle()

        val apres = viewModel.uiState.value as SearchUiState.Results
        assertTrue(apres.foods.none { it.id == RIZ.id }, "la fiche supprimee est restee affichee")
    }

    // --- Le bandeau de pastilles ----------------------------------------------

    @Test
    fun `une pastille seule, champ vide, liste des aliments`() = runTest(dispatcher) {
        // Le mode parcours.
        val viewModel = collecting()

        viewModel.onToggleCategory(FoodCategory.FRUITS)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertInstanceOf(SearchUiState.Results::class.java, state)
        assertEquals(listOf(POMME.id), (state as SearchUiState.Results).foods.map { it.id })
    }

    @Test
    fun `retirer la derniere pastille rend les raccourcis`() = runTest(dispatcher) {
        val viewModel = collecting()
        viewModel.onToggleCategory(FoodCategory.FRUITS)
        advanceUntilIdle()

        viewModel.onToggleCategory(FoodCategory.FRUITS)
        advanceUntilIdle()

        assertInstanceOf(SearchUiState.Shortcuts::class.java, viewModel.uiState.value)
    }

    @Test
    fun `une pastille retrecit une recherche en cours`() = runTest(dispatcher) {
        val viewModel = collecting()
        viewModel.onQueryChange("ri")
        advanceUntilIdle()

        viewModel.onToggleCategory(FoodCategory.FRUITS)
        advanceUntilIdle()

        // Le filtre peut vider la liste.
        assertInstanceOf(SearchUiState.Empty::class.java, viewModel.uiState.value)
    }

    @Test
    fun `Mon aliment ne rend que les fiches personnelles`() = runTest(dispatcher) {
        // Seule une fiche personnelle se supprime.
        val viewModel = collecting()

        viewModel.onToggleTrait(FoodTrait.PERSONAL)
        advanceUntilIdle()

        val state = viewModel.uiState.value as SearchUiState.Results
        assertEquals(listOf(PATES_DE_MAMIE.id), state.foods.map { it.id })
    }

    @Test
    fun `un rayon et une qualite se cumulent en ET`() = runTest(dispatcher) {
        val viewModel = collecting()
        viewModel.onToggleCategory(FoodCategory.FRUITS)
        advanceUntilIdle()

        viewModel.onToggleTrait(FoodTrait.FAVORITE)
        advanceUntilIdle()

        // « Favori + Fruits » : les deux.
        assertInstanceOf(SearchUiState.Empty::class.java, viewModel.uiState.value)
    }

    @Test
    fun `le bandeau garde ce qui est retenu`() = runTest(dispatcher) {
        val viewModel = collecting()

        viewModel.onToggleCategory(FoodCategory.FRUITS)
        viewModel.onToggleTrait(FoodTrait.FAVORITE)
        advanceUntilIdle()

        assertEquals(setOf(FoodCategory.FRUITS), viewModel.filter.value.categories)
        assertEquals(setOf(FoodTrait.FAVORITE), viewModel.filter.value.traits)
    }

    // --- La suggestion Open Food Facts -----------------------------------------

    @Test
    fun `la recherche distante ne part pas toute seule`() = runTest(dispatcher) {
        // Pas de recherche distante a la frappe.
        val appels = mutableListOf<String>()
        val viewModel = viewModel(
            ProductSearch { query, _ ->
                appels += query
                ProductResults.Found(emptyList())
            },
        )

        viewModel.onQueryChange("nutella")
        advanceUntilIdle()

        assertEquals(emptyList<String>(), appels, "le reseau a ete interroge a la frappe")
        assertEquals(RemoteSearch.Offered, viewModel.remote.value)
    }

    @Test
    fun `un tap va chercher le nom tape`() = runTest(dispatcher) {
        val viewModel = viewModel(ProductSearch { _, _ -> ProductResults.Found(listOf(NUTELLA)) })
        viewModel.onQueryChange("nutella")

        viewModel.onSearchRemotely()
        advanceUntilIdle()

        assertEquals(RemoteSearch.Results(listOf(NUTELLA)), viewModel.remote.value)
    }

    @Test
    fun `changer la requete retire les resultats distants`() = runTest(dispatcher) {
        // Changer la requete remet la ligne a zero.
        val viewModel = viewModel(ProductSearch { _, _ -> ProductResults.Found(listOf(NUTELLA)) })
        viewModel.onQueryChange("nutella")
        viewModel.onSearchRemotely()
        advanceUntilIdle()

        viewModel.onQueryChange("riz")

        assertEquals(RemoteSearch.Offered, viewModel.remote.value)
    }

    @Test
    fun `un service injoignable le dit, sans faire disparaitre la ligne`() = runTest(dispatcher) {
        // Offerte meme hors ligne.
        val viewModel = viewModel(ProductSearch { _, _ -> ProductResults.Unreachable })
        viewModel.onQueryChange("nutella")

        viewModel.onSearchRemotely()
        advanceUntilIdle()

        assertEquals(RemoteSearch.Unreachable, viewModel.remote.value)
    }

    @Test
    fun `une recherche distante sur un mot trop court ne part pas`() = runTest(dispatcher) {
        // Le meme seuil que la recherche locale.
        val appels = mutableListOf<String>()
        val viewModel = viewModel(
            ProductSearch { query, _ ->
                appels += query
                ProductResults.Found(emptyList())
            },
        )
        viewModel.onQueryChange("n")

        viewModel.onSearchRemotely()
        advanceUntilIdle()

        assertEquals(emptyList<String>(), appels)
    }

    // --- Outillage ------------------------------------------------------------

    /** Les citations sont un bouchon : leur lien au journal est éprouvé par `DiaryContract`. */
    private fun viewModel(
        distant: ProductSearch = ProductSearch { _, _ -> ProductResults.Unreachable },
        citations: FoodCitations = FoodCitations { 0 },
    ) = SearchViewModel(catalogue, catalogue, catalogue, citations, distant, catalogue)

    /** Un `ViewModel` collecté : `WhileSubscribed` ne produit rien sans abonné. */
    private fun TestScope.collecting(citations: FoodCitations = FoodCitations { 0 }): SearchViewModel {
        val viewModel = viewModel(citations = citations)
        backgroundScope.collect(viewModel)
        advanceUntilIdle()
        return viewModel
    }

    private fun CoroutineScope.collect(viewModel: SearchViewModel) {
        launch { viewModel.uiState.collect { } }
    }

    private companion object {
        /** Juste avant l'échéance de l'anti-rebond, en millisecondes. */
        const val BEFORE_DEADLINE = 100L

        /** Un produit tel que la source distante le rend : identifiant provisoire, date posée. */
        val NUTELLA = Food(
            id = FoodId("off-1"),
            source = FoodSource.OFF,
            sourceRef = "3017620422003",
            name = "Nutella",
            brand = "Ferrero",
            per100g = NutrientValues(kcal = 539.0),
        )

        val RIZ = Food(
            id = FoodId("f-riz"),
            source = FoodSource.CIQUAL,
            sourceRef = "9104",
            name = "Riz blanc, cuit",
            per100g = NutrientValues(kcal = 155.0),
        )

        val RIZ_COMPLET = Food(
            id = FoodId("f-riz-complet"),
            source = FoodSource.CIQUAL,
            sourceRef = "9105",
            name = "Riz complet, cuit",
            per100g = NutrientValues(kcal = 150.0),
        )

        /** Proposé par la table, jamais copié : son identifiant est provisoire. */
        val BLE = Food(
            id = FoodId("provisoire"),
            source = FoodSource.CIQUAL,
            sourceRef = "9010",
            name = "Ble tendre, cuit",
            category = FoodCategory.FECULENTS,
            per100g = NutrientValues(kcal = 130.0),
        )

        /** Le seul fruit du décor, et il n'est pas épinglé. */
        val POMME = Food(
            id = FoodId("f-pomme"),
            source = FoodSource.CIQUAL,
            sourceRef = "13039",
            name = "Pomme, chair et peau, crue",
            category = FoodCategory.FRUITS,
            per100g = NutrientValues(kcal = 54.0),
        )

        /** Un aliment personnel : aucun rayon, par décision. */
        val PATES_DE_MAMIE = Food(
            id = FoodId("f-pates"),
            source = FoodSource.CUSTOM,
            sourceRef = null,
            name = "Pates de mamie",
            category = null,
            per100g = NutrientValues(kcal = 320.0),
        )
    }
}
