package app.hexavore.feature.entry

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import app.hexavore.core.uitesting.Compteur
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.activeEnBas
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import app.hexavore.domain.diary.Dish
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * L'écran de validation branché sur son vrai `ViewModel` : un geste sur l'écran se juge à ce
 * que le journal contient ensuite, jamais à un texte affiché.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class EntryScreenTest : EntryViewModelFixture() {
    @get:Rule
    val compose = createComposeRule()

    private val ajout = Compteur()
    private val fermeture = Compteur()

    // Le décor est écrit pour JUnit 5 ; Robolectric tourne sous JUnit 4.
    @Before
    fun prepare() = setUp()

    @After
    fun range() = tearDown()

    @Test
    fun `un plat introuvable le dit et se referme`() {
        montre(viewModel(dishId = "absent"))

        compose.onNodeWithTag(EntryTestTags.UNAVAILABLE).assertIsDisplayed()
        compose.onNodeWithTag(EntryTestTags.SAVE).assertDoesNotExist()
        compose.assertAccessible()
        compose.onNodeWithTag(EntryTestTags.CLOSE).performClick()
        assertEquals(1, fermeture.fois)
    }

    @Test
    fun `un echec d ecriture propose de reessayer ou de fermer`() {
        val vm = viewModel()
        val formulaire = runBlocking { vm.content() }.form
        val reessai = Compteur()
        compose.setEcran {
            EntryScreen(EntryUiState.Error(formulaire), actions(vm).copy(onRetry = reessai.rappel))
        }

        compose.onNodeWithTag(EntryTestTags.WRITE_FAILED).assertIsDisplayed()
        compose.assertAccessible()
        compose.onNodeWithTag(EntryTestTags.RETRY).performClick()
        compose.onNodeWithTag(EntryTestTags.CLOSE).performClick()
        assertEquals(1, reessai.fois)
        assertEquals(1, fermeture.fois)
    }

    @Test
    fun `une saisie incomplete n ecrit rien`() {
        montre(viewModel())

        compose.onNodeWithTag(EntryTestTags.SAVE).activeEnBas()
        compose.waitForIdle()
        assertTrue("Une ligne vide a ete ecrite.", plats().isEmpty())
        compose.assertAccessible()
    }

    @Test
    fun `une ligne choisie, sa quantite changee, s enregistre telle quelle`() {
        val vm = viewModel()
        // La ligne vide d'une saisie neuve s'en va : seul l'aliment choisi reste.
        val vide = runBlocking { vm.content() }.form.lines.single().id
        ajouterAliment(vm)
        vm.onRemoveLine(vide)
        montre(vm)
        compose.assertAccessible()

        // La ligne est repliee : son tiroir porte la quantite.
        compose.onNodeWithTag(EntryTestTags.LINE).performClick()
        compose.onNodeWithTag(EntryTestTags.QUANTITY).performScrollTo().performTextReplacement("250")
        compose.onNodeWithTag(EntryTestTags.SAVE).activeEnBas()
        compose.waitForIdle()

        val ligne = plats().single().entries.single()
        assertEquals(250.0, ligne.quantity, 0.0)
        assertEquals(EntryUiState.Saved, vm.uiState.value)
    }

    @Test
    fun `ajouter une ligne ouvre la recherche`() {
        montre(viewModel())

        compose.onNodeWithTag(EntryTestTags.ADD_LINE).performScrollTo().activeEnBas()
        assertEquals(1, ajout.fois)
    }

    @Test
    fun `retirer la ligne la retire du brouillon`() {
        val vm = viewModel()
        ajouterAliment(vm)
        montre(vm)

        val avant = compose.onAllNodesWithTag(EntryTestTags.LINE).fetchSemanticsNodes().size
        assertTrue(avant >= 1)
        // Le retrait vit dans le tiroir de la ligne.
        compose.onAllNodesWithTag(EntryTestTags.LINE)[avant - 1].performClick()
        compose.onAllNodesWithTag(EntryTestTags.REMOVE_LINE)[0].performScrollTo().activeEnBas()
        compose.waitForIdle()

        assertEquals(avant - 1, runBlocking { vm.content() }.form.lines.size)
    }

    @Test
    fun `annuler referme sans rien ecrire`() {
        val vm = viewModel()
        ajouterAliment(vm)
        montre(vm)

        compose.onNodeWithTag(EntryTestTags.CANCEL).activeEnBas()
        assertEquals(1, fermeture.fois)
        assertTrue(plats().isEmpty())
    }

    private fun montre(vm: EntryViewModel) = compose.setEcran {
        val etat by vm.uiState.collectAsState()
        EntryScreen(etat, actions(vm))
    }

    private fun plats(): List<Dish> = runBlocking { diary.observeDay(jour).first() }

    /** Les actions de la route, sans l'appareil photo, que le test n'ouvre pas. */
    private fun actions(vm: EntryViewModel) = EntryActions(
        onLineEdit = vm::onLineEdit,
        onAddFood = ajout.rappel,
        onRemoveLine = vm::onRemoveLine,
        onSave = vm::onSave,
        onTitle = vm::onTitle,
        onMoment = vm::onMoment,
        onNaming = vm.favorite::propose,
        onDismissNaming = vm.favorite::dismiss,
        onFavorite = vm.favorite::save,
        onUnfavorite = vm.favorite::remove,
        onRemovePhoto = vm::onRemovePhoto,
        onShootPhoto = {},
        onPickPhoto = {},
        onReport = vm.filing::report,
        onCopyTo = vm.filing::copyTo,
        onCopyShown = vm.filing::copyShown,
        onReportFailureShown = vm.filing::reportFailureShown,
        onDelete = vm.filing::delete,
        onAskRevision = vm.revision::ask,
        onRevise = vm.revision::revise,
        onDismissRevision = vm.revision::dismiss,
        onUndoRevision = vm.revision::undo,
        onRetry = vm::onRetry,
        onClose = fermeture.rappel,
    )
}
