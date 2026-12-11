package app.hexavore.feature.settings

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import app.hexavore.core.uitesting.Appels
import app.hexavore.core.uitesting.Compteur
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.ProviderStatus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Les fournisseurs d'IA : une carte se déplie, la clé se tape, se révèle, se valide. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AiSettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val ouverts = Appels<AiProvider>()
    private val cles = Appels<String>()
    private val revele = Compteur()
    private val valide = Compteur()
    private val chercheCle = Appels<AiProvider>()

    private val pret = AiProvider.entries.first { it.status == ProviderStatus.READY && it.consoleUrl.isNotEmpty() }
    private val enReserve = AiProvider.entries.firstOrNull { it.status == ProviderStatus.SUSPENDED }

    @Test
    fun `une carte fermee s ouvre d un toucher, une carte en reserve ne s ouvre pas`() {
        montre(AiSettingsUiState(rows = lignes()))
        compose.assertAccessible()

        compose.onNodeWithTag(SettingsTestTags.provider(pret)).performScrollTo().performClick()
        enReserve?.let { compose.onNodeWithTag(SettingsTestTags.provider(it)).performScrollTo().performClick() }
        assertEquals(listOf(pret), ouverts.tous)
        compose.onNodeWithTag(SettingsTestTags.AI_KEY).assertDoesNotExist()
    }

    @Test
    fun `la cle tapee remplace l ancienne, se revele, se cherche, et se valide une fois le formulaire complet`() {
        montre(AiSettingsUiState(rows = lignes(), open = pret, form = complet()))
        compose.assertAccessible(setOf(SettingsTestTags.AI_ADVANCED))

        compose.onNodeWithTag(SettingsTestTags.AI_KEY).performScrollTo().performTextInput("x")
        compose.onNodeWithTag(SettingsTestTags.AI_REVEAL).performScrollTo().performClick()
        compose.onNodeWithTag(SettingsTestTags.AI_GET_KEY).performScrollTo().performClick()
        compose.onNodeWithTag(SettingsTestTags.AI_VALIDATE).performScrollTo().performClick()

        // Toucher le champ sélectionne toute la clé : on la remplace, on ne la corrige pas.
        assertEquals("x", cles.dernier)
        assertEquals(listOf(1, 1), listOf(revele.fois, valide.fois))
        assertEquals(listOf(pret), chercheCle.tous)
    }

    @Test
    fun `un formulaire incomplet ne se valide pas`() {
        montre(AiSettingsUiState(rows = lignes(), open = pret, form = complet().copy(apiKey = "")))

        compose.onNodeWithTag(SettingsTestTags.AI_VALIDATE).performScrollTo().performClick()
        assertEquals(0, valide.fois)
    }

    @Test
    fun `pendant la verification, la validation attend`() {
        montre(AiSettingsUiState(rows = lignes(), open = pret, form = complet(), check = KeyCheck.Running))

        compose.onNodeWithTag(SettingsTestTags.AI_VALIDATE).performScrollTo().assertIsNotEnabled()
    }

    private fun lignes() = AiProvider.entries.map {
        ProviderRow(
            provider = it,
            configured = false,
            active = false,
            suspended = it.status == ProviderStatus.SUSPENDED,
        )
    }

    private fun complet() = ProviderForm(apiKey = "cle-de-test", model = "modele", baseUrl = pret.defaultBaseUrl)

    private fun montre(etat: AiSettingsUiState) = compose.setEcran {
        AiSettingsScreen(
            state = etat,
            actions = AiSettingsActions(
                onOpen = ouverts::recoit,
                onKey = cles::recoit,
                onModel = {},
                onBaseUrl = {},
                onReveal = revele.rappel,
                onValidate = valide.rappel,
                onValidationShown = {},
                onGetKey = chercheCle::recoit,
                onClose = {},
            ),
        )
    }
}
