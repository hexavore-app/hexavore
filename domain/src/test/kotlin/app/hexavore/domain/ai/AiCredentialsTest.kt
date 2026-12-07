package app.hexavore.domain.ai

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Ce qui est enregistré, et ce qu'on envoie. Les outils partent si l'analyse approfondie
 * est demandée **et** possible ; un état incohérent se lit comme « aucun fournisseur
 * utilisable ».
 */
class AiCredentialsTest {
    @Test
    fun `un fournisseur qui sait appeler des outils recoit l analyse approfondie`() {
        val configuration = setup(AiProvider.ANTHROPIC).activeConfiguration()

        assertTrue(configuration?.deepAnalysis == true)
    }

    @Test
    fun `un fournisseur sans outillage ne la recoit pas`() {
        // Seule compte la capacite du fournisseur a appeler des outils.
        assertFalse(AiProvider.OPENAI.tooling, "le cas suppose un fournisseur sans outillage")

        val configuration = setup(AiProvider.OPENAI).activeConfiguration()

        assertFalse(configuration?.deepAnalysis == true)
    }

    @Test
    fun `la configuration porte ce qui a ete enregistre`() {
        val configuration = setup(AiProvider.GEMINI).activeConfiguration()

        assertEquals(AiProvider.GEMINI, configuration?.provider)
        assertEquals("modele-de-test", configuration?.model)
    }

    @Test
    fun `aucun fournisseur actif ne donne aucune configuration`() {
        assertNull(AiSetup().activeConfiguration())
    }

    @Test
    fun `un fournisseur actif sans cle ne donne aucune configuration`() {
        // Un fichier abime : un manque, pas un plantage.
        val setup = AiSetup(active = AiProvider.ANTHROPIC, credentials = emptyMap())

        assertNull(setup.activeConfiguration())
    }

    private fun setup(provider: AiProvider) = AiSetup(
        active = provider,
        credentials = mapOf(
            provider to ProviderCredentials(
                apiKey = ApiKey("cle-de-test"),
                model = "modele-de-test",
                baseUrl = "https://exemple.test/",
            ),
        ),
    )
}
