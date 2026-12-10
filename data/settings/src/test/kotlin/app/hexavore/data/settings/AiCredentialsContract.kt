package app.hexavore.data.settings

import app.hexavore.core.testing.firstAfter
import app.hexavore.domain.ai.AiCredentials
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.AiSettings
import app.hexavore.domain.ai.ApiKey
import app.hexavore.domain.ai.ProviderCredentials
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Ce que les deux implémentations des réglages d'IA doivent tenir. Le chiffrement n'est pas
 * éprouvé ici (il demande un appareil) : seulement le rangement, derrière `SecretCipher`.
 */
abstract class AiCredentialsContract {
    /** Le magasin sous test, vide. Tout ce que les cas contiennent y entre par les ports. */
    protected abstract fun store(): AiCredentialsView

    @Test
    fun `au depart, aucun fournisseur n est configure`() = runBlocking {
        val magasin = store()

        assertNull("une configuration est apparue de nulle part", magasin.current())
        assertNull(magasin.observe().first().active)
        // Une installation neuve n'a aucune entree.
        assertEquals(emptyMap<AiProvider, ProviderCredentials>(), magasin.observe().first().credentials)
    }

    @Test
    fun `une cle enregistree se relit entiere`() = runBlocking {
        val magasin = store()

        magasin.save(AiProvider.ANTHROPIC, CLE)

        // L'objet entier.
        assertEquals(CLE, magasin.observe().first().credentials[AiProvider.ANTHROPIC])
    }

    @Test
    fun `enregistrer une cle rend son fournisseur actif`() = runBlocking {
        // Renseigner une premiere cle l'active.
        val magasin = store()

        magasin.save(AiProvider.ANTHROPIC, CLE)

        assertEquals(AiProvider.ANTHROPIC, magasin.observe().first().active)
        assertEquals(CLE.apiKey, magasin.current()?.apiKey)
    }

    @Test
    fun `la configuration active porte le fournisseur, le modele et l URL`() = runBlocking {
        val magasin = store()

        magasin.save(AiProvider.ANTHROPIC, CLE)

        val configuration = magasin.current()
        assertEquals(AiProvider.ANTHROPIC, configuration?.provider)
        assertEquals(CLE.model, configuration?.model)
        assertEquals(CLE.baseUrl, configuration?.baseUrl)
    }

    @Test
    fun `reenregistrer remplace au lieu d empiler`() = runBlocking {
        val magasin = store()
        magasin.save(AiProvider.ANTHROPIC, CLE)

        magasin.save(AiProvider.ANTHROPIC, CLE.copy(apiKey = ApiKey("sk-ant-corrigee")))

        assertEquals(ApiKey("sk-ant-corrigee"), magasin.current()?.apiKey)
        assertEquals(1, magasin.observe().first().credentials.size)
    }

    @Test
    fun `effacer une cle la retire, et retire ce qui s en servait`() = runBlocking {
        val magasin = store()
        magasin.save(AiProvider.ANTHROPIC, CLE)

        magasin.forget(AiProvider.ANTHROPIC)

        assertNull("une cle effacee ne doit plus servir", magasin.current())
        assertNull(magasin.observe().first().active)
        assertEquals(emptyMap<AiProvider, ProviderCredentials>(), magasin.observe().first().credentials)
    }

    @Test
    fun `on n active pas un fournisseur qu on n a pas renseigne`() = runBlocking {
        // On n'active qu'un fournisseur renseigne.
        val magasin = store()

        magasin.activate(AiProvider.ANTHROPIC)

        assertNull(magasin.observe().first().active)
    }

    @Test
    fun `le flux reemet sur ecriture`() = runBlocking {
        // Le flux re-emet.
        val magasin = store()

        val emis = magasin.observe().firstAfter(
            write = { magasin.save(AiProvider.ANTHROPIC, CLE) },
            matching = { it.active == AiProvider.ANTHROPIC },
        )

        assertEquals(CLE, emis.credentials[AiProvider.ANTHROPIC])
    }

    private companion object {
        val CLE = ProviderCredentials(
            apiKey = ApiKey("sk-ant-de-test"),
            model = "claude-opus-5",
            baseUrl = "https://api.anthropic.com/",
        )
    }
}

/** Les deux ports vus ensemble : écrire par l'un, lire par l'autre. */
interface AiCredentialsView :
    AiCredentials,
    AiSettings
