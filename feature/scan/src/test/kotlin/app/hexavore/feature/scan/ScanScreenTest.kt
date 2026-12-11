package app.hexavore.feature.scan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import app.hexavore.core.uitesting.Appels
import app.hexavore.core.uitesting.Compteur
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import app.hexavore.domain.food.Barcode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Le scan, sans caméra : Robolectric n'en a pas. On juge ce qui se pose sur l'aperçu, et
 * l'écran quand la permission manque.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScanScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val code = requireNotNull(Barcode.of("3017620422003"))

    @Test
    fun `sans permission, l ecran dit pourquoi et se referme`() {
        val fermeture = Compteur()
        compose.setEcran {
            ScanScreen(
                state = ScanUiState.Scanning,
                resumeKey = 0,
                actions = ScanActions(
                    onBarcode = {},
                    onFrame = {},
                    onRetry = {},
                    onCreateFood = {},
                    onSearchByName = {},
                    onClose = fermeture.rappel,
                ),
            )
        }

        compose.onNodeWithTag(ScanTestTags.PERMISSION).assertIsDisplayed()
        compose.assertAccessible()
        compose.onNodeWithTag(ScanTestTags.CLOSE).performClick()
        assertEquals(1, fermeture.fois)
    }

    @Test
    fun `pendant la lecture, une consigne`() {
        viseur(ScanUiState.Scanning)
        compose.onNodeWithTag(ScanTestTags.HINT).assertIsDisplayed()
    }

    @Test
    fun `un code lu se cherche, sans geste possible`() {
        viseur(ScanUiState.Looking)
        compose.onNodeWithTag(ScanTestTags.LOOKING).assertIsDisplayed()
        compose.onNodeWithTag(ScanTestTags.CREATE).assertDoesNotExist()
    }

    @Test
    fun `un code inconnu propose de creer, de chercher par le nom ou de recommencer`() {
        val gestes = Appels<String>()
        viseur(
            ScanUiState.Unknown(code),
            onRetry = { gestes.recoit("recommencer") },
            onCreateFood = { gestes.recoit("creer ${it.value}") },
            onSearchByName = { gestes.recoit("chercher") },
        )
        compose.assertAccessible()

        compose.onNodeWithTag(ScanTestTags.CREATE).performClick()
        compose.onNodeWithTag(ScanTestTags.SEARCH_BY_NAME).performClick()
        compose.onNodeWithTag(ScanTestTags.RETRY).performClick()
        assertEquals(listOf("creer ${code.value}", "chercher", "recommencer"), gestes.tous)
    }

    @Test
    fun `hors ligne, les memes issues`() {
        viseur(ScanUiState.Unreachable(code))
        compose.onNodeWithTag(ScanTestTags.OUTCOME).assertIsDisplayed()
        compose.onNodeWithTag(ScanTestTags.CREATE).assertExists()
    }

    private fun viseur(
        etat: ScanUiState,
        onRetry: () -> Unit = {},
        onCreateFood: (Barcode) -> Unit = {},
        onSearchByName: () -> Unit = {},
    ) {
        compose.setEcran {
            Box(Modifier.fillMaxSize()) { Viewfinder(etat, onRetry, onCreateFood, onSearchByName) }
        }
    }
}
