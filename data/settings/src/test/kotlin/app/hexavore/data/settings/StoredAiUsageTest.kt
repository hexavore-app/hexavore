package app.hexavore.data.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hexavore.core.testing.TestDispatchers
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.TokenUsage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Le compteur sur de vraies préférences : il accumule, et relit un nom de modèle
 * quelconque.
 */
@RunWith(RobolectricTestRunner::class)
class StoredAiUsageTest {
    private val preferences = ApplicationProvider
        .getApplicationContext<Context>()
        .getSharedPreferences("usage-test", Context.MODE_PRIVATE)

    private val usage = StoredAiUsage(preferences, TestDispatchers(UnconfinedTestDispatcher()))

    @Test
    fun `les appels s additionnent`() = runTest {
        usage.record(AiProvider.ANTHROPIC, "claude-opus-5", TokenUsage(input = 900, output = 80))
        usage.record(AiProvider.ANTHROPIC, "claude-opus-5", TokenUsage(input = 100, output = 20))

        val entry = usage.observe().first().single()

        assertEquals(2, entry.calls.toLong())
        assertEquals(1000, entry.input.toLong())
        assertEquals(100, entry.output.toLong())
    }

    @Test
    fun `un appel sans jetons compte quand meme`() = runTest {
        // Un appel sans jetons connus compte quand meme.
        usage.record(AiProvider.GEMINI, "gemini-3.7-flash", usage = null)

        val entry = usage.observe().first().single()

        assertEquals(1, entry.calls.toLong())
        assertEquals(0, entry.input.toLong())
    }

    @Test
    fun `chaque modele a son compte`() = runTest {
        // Un compte par modele.
        usage.record(AiProvider.ANTHROPIC, "claude-opus-5", TokenUsage(input = 10, output = 1))
        usage.record(AiProvider.ANTHROPIC, "claude-haiku-4-5", TokenUsage(input = 20, output = 2))

        val entries = usage.observe().first()

        assertEquals(2, entries.size.toLong())
        assertEquals(setOf("claude-opus-5", "claude-haiku-4-5"), entries.map { it.model }.toSet())
    }

    @Test
    fun `un modele au nom biscornu se relit`() = runTest {
        // Un nom de modele quelconque.
        val biscornu = "relais/local:mon-modele,v2"
        usage.record(AiProvider.COMPATIBLE, biscornu, TokenUsage(input = 5, output = 5))

        val entry = usage.observe().first().single()

        assertEquals(biscornu, entry.model)
        assertEquals(AiProvider.COMPATIBLE, entry.provider)
    }

    @Test
    fun `une cle etrangere au compteur est ignoree`() = runTest {
        // Les autres cles du fichier ne sont pas des comptes.
        preferences.edit().putString("anthropic.key", "sk-ant-de-test").apply()
        usage.record(AiProvider.ANTHROPIC, "claude-opus-5", TokenUsage(input = 1, output = 1))

        assertEquals(1, usage.observe().first().size.toLong())
    }

    @Test
    fun `le compte le plus lourd vient en premier`() = runTest {
        usage.record(AiProvider.ANTHROPIC, "petit", TokenUsage(input = 1, output = 1))
        usage.record(AiProvider.ANTHROPIC, "gros", TokenUsage(input = 900, output = 900))

        assertTrue(usage.observe().first().first().model == "gros")
    }
}
