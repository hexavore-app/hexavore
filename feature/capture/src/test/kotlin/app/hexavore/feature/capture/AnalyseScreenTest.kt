package app.hexavore.feature.capture

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import app.hexavore.core.media.MealCapture
import app.hexavore.core.uitesting.Appels
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import app.hexavore.domain.ai.AiError
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** L'analyse : une photo ou une phrase, l'attente qui s'annule, l'échec qui renvoie à la main. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AnalyseScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val gestes = Appels<String>()

    @Test
    fun `sans photo ni phrase, rien ne part, et les deux boutons ronds donnent une image`() {
        montre(AnalyseUiState())
        compose.assertAccessible()

        compose.onNodeWithTag(AnalyseTestTags.SUBMIT).performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag(AnalyseTestTags.SHOOT).performClick()
        compose.onNodeWithTag(AnalyseTestTags.PICK).performClick()
        compose.onNodeWithTag(AnalyseTestTags.TEXT).performTextInput("deux oeufs")
        assertEquals(listOf("photo", "galerie", "texte deux oeufs"), gestes.tous)
    }

    @Test
    fun `une phrase suffit pour lancer l analyse`() {
        montre(AnalyseUiState(text = "deux oeufs"))

        compose.onNodeWithTag(AnalyseTestTags.SUBMIT).performScrollTo().performClick()
        assertEquals(listOf("analyser"), gestes.tous)
    }

    @Test
    fun `pendant l analyse, l attente se dit et s annule`() {
        montre(AnalyseUiState(text = "deux oeufs", analysing = true))

        compose.onNodeWithTag(AnalyseTestTags.SUBMIT).assertDoesNotExist()
        compose.onNodeWithTag(AnalyseTestTags.RUNNING).assertIsDisplayed()
        compose.assertAccessible()
        compose.onNodeWithTag(AnalyseTestTags.CANCEL).performClick()
        assertEquals(listOf("annuler"), gestes.tous)
    }

    @Test
    fun `un echec se dit, et la saisie manuelle est offerte`() {
        montre(AnalyseUiState(text = "deux oeufs", error = AiError.NoNetwork))

        compose.onNodeWithTag(AnalyseTestTags.FAILURE).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(AnalyseTestTags.MANUAL).performScrollTo().performClick()
        assertEquals(listOf("main"), gestes.tous)
    }

    @Test
    fun `l avertissement avant la premiere photo s accepte ou se refuse`() {
        montre(AnalyseUiState(consentNeeded = true, provider = "Fournisseur"))
        compose.assertAccessible()

        compose.onNodeWithTag(AnalyseTestTags.CONSENT_ACCEPT).performClick()
        compose.onNodeWithTag(AnalyseTestTags.CONSENT_DECLINE).performClick()
        assertEquals(listOf("accepter", "refuser"), gestes.tous)
    }

    private fun montre(etat: AnalyseUiState) = compose.setEcran {
        AnalyseScreen(
            state = etat,
            capture = MealCapture(shoot = { gestes.recoit("photo") }, pick = { gestes.recoit("galerie") }),
            actions = AnalyseActions(
                onRemovePhoto = { gestes.recoit("retirer") },
                onText = { gestes.recoit("texte $it") },
                onAnalyse = { gestes.recoit("analyser") },
                onCancel = { gestes.recoit("annuler") },
                onConsent = { gestes.recoit("accepter") },
                onConsentDeclined = { gestes.recoit("refuser") },
                onManual = { gestes.recoit("main") },
                onClose = {},
            ),
        )
    }
}
