package app.hexavore.feature.search

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.hexavore.core.uitesting.Appels
import app.hexavore.core.uitesting.Compteur
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.activeEnBas
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodFilter
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodSource
import app.hexavore.domain.nutrition.NutrientValues
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** La recherche, par ses états : chacun se montre, répond, et se laisse lire par TalkBack. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SearchScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `sans rien de recent, une premiere fois qui explique`() {
        montre(SearchUiState.Shortcuts(recent = emptyList(), favorites = emptyList()))

        compose.onNodeWithTag(SearchTestTags.FIRST_TIME).assertIsDisplayed()
        compose.onNodeWithTag(SearchTestTags.MANUAL_ENTRY).assertExists()
        compose.assertAccessible()
    }

    @Test
    fun `les raccourcis se choisissent d un toucher`() {
        val choisis = Appels<Food>()
        montre(
            SearchUiState.Shortcuts(recent = listOf(RIZ), favorites = listOf(PATES)),
            actions().copy(onPick = choisis::recoit),
        )

        compose.assertAccessible()
        compose.onNodeWithTag(SearchTestTags.food(RIZ.id)).performClick()
        compose.onNodeWithTag(SearchTestTags.food(PATES.id)).performClick()
        assertEquals(listOf(RIZ, PATES), choisis.tous)
    }

    @Test
    fun `la recherche en cours ne montre ni resultat ni absence`() {
        montre(SearchUiState.Searching)

        compose.onNodeWithTag(SearchTestTags.SEARCHING).assertIsDisplayed()
        compose.onNodeWithTag(SearchTestTags.NO_RESULT).assertDoesNotExist()
        compose.assertAccessible()
    }

    @Test
    fun `un resultat s epingle, et seule une fiche personnelle se supprime`() {
        val epingles = Appels<Food>()
        val supprimes = Appels<Food>()
        montre(
            SearchUiState.Results("ri", listOf(RIZ, PATES)),
            actions().copy(onToggleFavorite = epingles::recoit, onDelete = supprimes::recoit),
        )

        compose.assertAccessible()
        compose.onNodeWithTag(SearchTestTags.delete(RIZ.id)).assertDoesNotExist()
        compose.onNodeWithTag(SearchTestTags.pin(RIZ.id)).performClick()
        compose.onNodeWithTag(SearchTestTags.delete(PATES.id)).performClick()
        assertEquals(listOf(RIZ), epingles.tous)
        assertEquals(listOf(PATES), supprimes.tous)
    }

    @Test
    fun `sans resultat, la recherche en ligne se demande d un toucher`() {
        val enLigne = Compteur()
        montre(SearchUiState.Empty("quinoa"), actions().copy(onSearchRemotely = enLigne.rappel), RemoteSearch.Offered)

        compose.onNodeWithTag(SearchTestTags.NO_RESULT).assertIsDisplayed()
        compose.assertAccessible()
        compose.onNodeWithTag(SearchTestTags.REMOTE).performClick()
        assertEquals(1, enLigne.fois)
    }

    @Test
    fun `la saisie manuelle part avec la requete`() {
        val manuelles = Appels<String>()
        montre(SearchUiState.Empty("quinoa"), actions().copy(onManualEntry = manuelles::recoit), requete = " quinoa ")

        compose.onNodeWithTag(SearchTestTags.MANUAL_ENTRY).activeEnBas()
        assertEquals(listOf("quinoa"), manuelles.tous)
    }

    @Test
    fun `chaque frappe part vers le modele`() {
        val requetes = Appels<String>()
        montre(SearchUiState.Shortcuts(emptyList(), emptyList()), actions().copy(onQueryChange = requetes::recoit))

        compose.onNodeWithTag(SearchTestTags.QUERY).performTextInput("riz")
        assertEquals("riz", requetes.dernier)
    }

    @Test
    fun `un echec de lecture se dit, sans saisie manuelle, et se referme`() {
        val fermeture = Compteur()
        montre(SearchUiState.Error, actions().copy(onClose = fermeture.rappel))

        compose.onNodeWithTag(SearchTestTags.READ_FAILED).assertIsDisplayed()
        compose.onNodeWithTag(SearchTestTags.MANUAL_ENTRY).assertDoesNotExist()
        compose.assertAccessible()
        compose.onNodeWithTag(SearchTestTags.CLOSE).performClick()
        assertEquals(1, fermeture.fois)
    }

    private fun montre(
        etat: SearchUiState,
        actions: SearchActions = actions(),
        distante: RemoteSearch = RemoteSearch.Offered,
        requete: String = "",
    ) = compose.setEcran {
        SearchScreen(state = etat, query = requete, filter = FoodFilter(), remote = distante, actions = actions)
    }

    private fun actions() = SearchActions(
        onQueryChange = {},
        onPick = {},
        onToggleFavorite = {},
        onDelete = {},
        onToggleCategory = {},
        onToggleTrait = {},
        onManualEntry = {},
        onSearchRemotely = {},
        onClose = {},
    )

    private companion object {
        val RIZ = Food(
            id = FoodId("f-riz"),
            source = FoodSource.CIQUAL,
            sourceRef = "9104",
            name = "Riz blanc, cuit",
            per100g = NutrientValues(kcal = 155.0),
        )

        /** Une fiche personnelle : elle seule porte une corbeille. */
        val PATES = Food(
            id = FoodId("f-pates"),
            source = FoodSource.CUSTOM,
            sourceRef = null,
            name = "Pates de mamie",
            per100g = NutrientValues(kcal = 320.0),
        )
    }
}
