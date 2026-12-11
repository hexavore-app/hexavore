package app.hexavore.feature.search

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import app.hexavore.core.uitesting.Appels
import app.hexavore.core.uitesting.Compteur
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.activeEnBas
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import app.hexavore.domain.diary.FavoriteComponent
import app.hexavore.domain.diary.FavoriteDish
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.diary.QuantityUnit
import app.hexavore.domain.food.Barcode
import app.hexavore.domain.food.FoodContribution
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.nutrition.NutrientValues
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Les favoris et l'aliment personnel, les deux autres écrans de la recherche. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FavoritesAndCustomFoodScreenTest {
    @get:Rule
    val compose = createComposeRule()

    // --- Favoris ---------------------------------------------------------------

    @Test
    fun `sans favori, l ecran dit qu il n y en a pas, pas qu aucun ne correspond`() {
        favoris(FavoritesUiState.Content(query = "", favorites = emptyList()))

        compose.onNodeWithTag(SearchTestTags.FAVORITES_EMPTY).assertIsDisplayed()
        compose.onNodeWithTag(SearchTestTags.FAVORITES_NONE_MATCHING).assertDoesNotExist()
        compose.assertAccessible()
    }

    @Test
    fun `un filtre sans reponse dit qu aucun ne correspond`() {
        favoris(FavoritesUiState.Content(query = "zz", favorites = emptyList()))

        compose.onNodeWithTag(SearchTestTags.FAVORITES_NONE_MATCHING).assertIsDisplayed()
        compose.onNodeWithTag(SearchTestTags.FAVORITES_EMPTY).assertDoesNotExist()
    }

    @Test
    fun `un echec de lecture se dit, et l ecran se referme`() {
        val fermeture = Compteur()
        favoris(FavoritesUiState.Error, onClose = fermeture.rappel)

        compose.onNodeWithTag(SearchTestTags.FAVORITES_ERROR).assertIsDisplayed()
        compose.onNodeWithTag(SearchTestTags.FAVORITES_QUERY).assertDoesNotExist()
        compose.assertAccessible()
        compose.onNodeWithTag(SearchTestTags.FAVORITES_CLOSE).activeEnBas()
        assertEquals(1, fermeture.fois)
    }

    @Test
    fun `un favori se choisit d un toucher, se modifie ou se supprime d un appui long`() {
        val choisis = Appels<FavoriteDishId>()
        val modifies = Appels<FavoriteDishId>()
        val supprimes = Appels<FavoriteDishId>()
        favoris(
            FavoritesUiState.Content(query = "", favorites = listOf(PETIT_DEJ)),
            onPick = choisis::recoit,
            onEdit = modifies::recoit,
            onDelete = supprimes::recoit,
        )
        compose.assertAccessible()

        val ligne = compose.onNodeWithTag(SearchTestTags.favorite(PETIT_DEJ.id))
        ligne.performClick()
        ligne.performTouchInput { longClick() }
        compose.onNodeWithTag(SearchTestTags.FAVORITE_EDIT).performClick()
        ligne.performTouchInput { longClick() }
        compose.assertAccessible()
        compose.onNodeWithTag(SearchTestTags.FAVORITE_DELETE).performClick()

        assertEquals(listOf(PETIT_DEJ.id), choisis.tous)
        assertEquals(listOf(PETIT_DEJ.id), modifies.tous)
        assertEquals(listOf(PETIT_DEJ.id), supprimes.tous)
    }

    @Test
    fun `le filtre des favoris part vers le modele`() {
        val requetes = Appels<String>()
        favoris(FavoritesUiState.Content(query = "", favorites = listOf(PETIT_DEJ)), onQueryChange = requetes::recoit)

        compose.onNodeWithTag(SearchTestTags.FAVORITES_QUERY).performTextInput("pain")
        assertEquals("pain", requetes.dernier)
    }

    // --- Aliment personnel -----------------------------------------------------

    @Test
    fun `un formulaire incomplet explique ce qui manque au lieu d enregistrer`() {
        val enregistre = Compteur()
        aliment(
            CustomFoodUiState.Editing(CustomFoodForm(), saving = false),
            actionsAliment().copy(onSave = enregistre.rappel),
        )

        compose.assertAccessible()
        compose.onNodeWithTag(SearchTestTags.CUSTOM_INCOMPLETE).assertDoesNotExist()
        compose.onNodeWithTag(SearchTestTags.CUSTOM_SAVE).activeEnBas()
        compose.onNodeWithTag(SearchTestTags.CUSTOM_INCOMPLETE).assertExists()
        assertEquals(0, enregistre.fois)
    }

    @Test
    fun `un formulaire complet s enregistre, et le nom tape part vers le modele`() {
        val enregistre = Compteur()
        val noms = Appels<String>()
        aliment(
            CustomFoodUiState.Editing(COMPLET, saving = false),
            actionsAliment().copy(onSave = enregistre.rappel, onNameChange = noms::recoit),
        )

        compose.onNodeWithTag(SearchTestTags.CUSTOM_NAME).performTextInput(" bio")
        compose.onNodeWithTag(SearchTestTags.CUSTOM_SAVE).activeEnBas()
        assertEquals(1, enregistre.fois)
        assertEquals(COMPLET.name + " bio", noms.dernier)
    }

    @Test
    fun `un echec d ecriture propose de reessayer ou d annuler`() {
        val reessai = Compteur()
        val fermeture = Compteur()
        aliment(
            CustomFoodUiState.Error(COMPLET),
            actionsAliment().copy(onRetry = reessai.rappel, onClose = fermeture.rappel),
        )

        compose.onNodeWithTag(SearchTestTags.CUSTOM_WRITE_FAILED).assertIsDisplayed()
        compose.assertAccessible()
        compose.onNodeWithTag(SearchTestTags.CUSTOM_RETRY).performClick()
        compose.onNodeWithTag(SearchTestTags.CUSTOM_CANCEL).performClick()
        assertEquals(listOf(1, 1), listOf(reessai.fois, fermeture.fois))
    }

    @Test
    fun `la proposition de reverser la fiche s accepte ou se refuse`() {
        val accepte = Compteur()
        val refuse = Compteur()
        val proposition = FoodContribution(
            barcode = requireNotNull(Barcode.of("3017620422003")),
            name = COMPLET.name,
            brand = null,
            per100g = NutrientValues(kcal = 250.0),
            servingGrams = null,
        )
        aliment(
            CustomFoodUiState.Offering(FoodId("f-perso"), proposition),
            actionsAliment().copy(onContribute = accepte.rappel, onDeclineContribution = refuse.rappel),
        )

        compose.assertAccessible()
        compose.onNodeWithTag(SearchTestTags.CONTRIBUTE).performClick()
        compose.onNodeWithTag(SearchTestTags.DECLINE).performClick()
        assertEquals(listOf(1, 1), listOf(accepte.fois, refuse.fois))
    }

    private fun favoris(
        etat: FavoritesUiState,
        onQueryChange: (String) -> Unit = {},
        onPick: (FavoriteDishId) -> Unit = {},
        onEdit: (FavoriteDishId) -> Unit = {},
        onDelete: (FavoriteDishId) -> Unit = {},
        onClose: () -> Unit = {},
    ) = compose.setEcran { FavoritesScreen(etat, onQueryChange, onPick, onEdit, onDelete, onClose) }

    private fun aliment(etat: CustomFoodUiState, actions: CustomFoodActions) =
        compose.setEcran { CustomFoodScreen(etat, actions) }

    private fun actionsAliment() = CustomFoodActions(
        onNameChange = {},
        onBrandChange = {},
        onServingChange = {},
        onMacroChange = { _, _ -> },
        onSave = {},
        onRetry = {},
        onContribute = {},
        onDeclineContribution = {},
        onClose = {},
    )

    private companion object {
        val PETIT_DEJ = FavoriteDish(
            id = FavoriteDishId("fav-1"),
            name = "Petit-déjeuner",
            components = listOf(
                FavoriteComponent(
                    name = "Pain",
                    quantity = 60.0,
                    unit = QuantityUnit.Gram,
                    grams = 60.0,
                    values = NutrientValues(kcal = 160.0),
                ),
            ),
        )

        val COMPLET = CustomFoodForm(
            name = "Granola maison",
            macros = app.hexavore.domain.nutrition.Macro.entries.associateWith { "10" },
        )
    }
}
