package app.hexavore.domain.ai

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

/**
 * La clé ne sort pas par `toString()` : l'intercepteur protège le réseau, pas un journal ni
 * un rapport de plantage.
 */
class ApiKeyTest {
    @Test
    fun `une cle ne s imprime pas`() {
        assertEquals("***", ApiKey(SECRET).toString())
    }

    @Test
    fun `la configuration qui la porte ne l imprime pas non plus`() {
        // Le `toString()` genere d'une data class part seul dans un journal.
        val configuration = AiConfiguration(
            provider = AiProvider.ANTHROPIC,
            apiKey = ApiKey(SECRET),
            model = "claude-opus-5",
            baseUrl = "https://api.anthropic.com/",
        )

        assertFalse(configuration.toString().contains(SECRET), configuration.toString())
    }

    @Test
    fun `elle reste lisible pour le seul appelant qui en a besoin`() {
        assertEquals(SECRET, ApiKey(SECRET).value)
    }

    private companion object {
        const val SECRET = "sk-ant-jamais-dans-un-journal"
    }
}
