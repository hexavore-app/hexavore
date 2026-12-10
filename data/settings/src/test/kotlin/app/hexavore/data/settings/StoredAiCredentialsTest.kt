package app.hexavore.data.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hexavore.core.testing.TestDispatchers
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.ApiKey
import app.hexavore.domain.ai.ProviderCredentials
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Le contrat sur de vraies préférences, avec un faux chiffrement : `KeystoreCipher` demande
 * un appareil.
 */
@RunWith(RobolectricTestRunner::class)
class StoredAiCredentialsTest : AiCredentialsContract() {
    override fun store(): AiCredentialsView = view(ReversingCipher())

    @Test
    fun `une cle dont le chiffre ne s ouvre plus se lit comme absente`() = runBlocking {
        // Une cle qui ne se dechiffre plus : rien ici, pas une chaine vide.
        val illisible = ReversingCipher(readable = false)
        val magasin = view(ReversingCipher())
        magasin.save(AiProvider.ANTHROPIC, CLE)

        val relu = view(illisible)

        assertNull("un chiffre illisible ne doit pas passer pour une cle", relu.current())
        assertEquals(emptyMap<AiProvider, ProviderCredentials>(), relu.observe().first().credentials)
        // Et aucun fournisseur actif.
        assertNull("aucun fournisseur ne peut etre actif sans cle", relu.observe().first().active)
    }

    @Test
    fun `la cle n est pas ecrite en clair dans les preferences`() = runBlocking {
        val magasin = view(ReversingCipher())

        magasin.save(AiProvider.ANTHROPIC, CLE)

        val tout = preferences.all.values.joinToString(separator = " ")
        assertEquals(false, tout.contains(CLE.apiKey.value))
    }

    @Test
    fun `le modele et l URL ne sont pas chiffres`() = runBlocking {
        // Seule la cle est chiffree.
        val magasin = view(ReversingCipher())

        magasin.save(AiProvider.ANTHROPIC, CLE)

        val tout = preferences.all.values.joinToString(separator = " ")
        assertEquals(true, tout.contains(CLE.model))
    }

    private val preferences by lazy {
        ApplicationProvider
            .getApplicationContext<Context>()
            .getSharedPreferences("ai_settings_test", Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() }
    }

    private fun view(cipher: SecretCipher): AiCredentialsView {
        val stored = StoredAiCredentials(
            preferences,
            cipher,
            TestDispatchers(UnconfinedTestDispatcher()),
        )
        return object : AiCredentialsView, app.hexavore.domain.ai.AiCredentials by stored {
            override suspend fun current() = stored.current()
        }
    }

    private companion object {
        val CLE = ProviderCredentials(
            apiKey = ApiKey("sk-ant-de-test"),
            model = "claude-opus-5",
            baseUrl = "https://api.anthropic.com/",
        )
    }
}

/**
 * Inverse la chaîne : le stocké diffère du saisi, et l'aller-retour se referme. `readable =
 * false` imite un trousseau qui a perdu sa clé.
 */
private class ReversingCipher(private val readable: Boolean = true) : SecretCipher {
    override fun encrypt(plain: String): String = plain.reversed()

    override fun decrypt(encoded: String): String? = encoded.reversed().takeIf { readable }
}
