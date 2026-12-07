package app.hexavore.data.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import app.hexavore.domain.ai.AiConfiguration
import app.hexavore.domain.ai.AiCredentials
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.AiSettings
import app.hexavore.domain.ai.AiSetup
import app.hexavore.domain.ai.ApiKey
import app.hexavore.domain.ai.ProviderCredentials
import app.hexavore.domain.ai.activeConfiguration
import app.hexavore.domain.concurrency.DispatcherProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/**
 * Les réglages d'IA sur l'appareil : seule la clé est chiffrée ([SecretCipher]), le modèle
 * et l'URL ne sont pas des secrets.
 *
 * Un état en mémoire alimente le flux, plutôt qu'un écouteur de `SharedPreferences`,
 * qu'Android peut laisser tomber faute de référence forte. Une classe pour deux ports.
 */
internal class StoredAiCredentials(
    private val preferences: SharedPreferences,
    private val cipher: SecretCipher,
    private val dispatchers: DispatcherProvider,
) : AiCredentials,
    AiSettings {
    private val setup = MutableStateFlow(preferences.readSetup(cipher))

    override fun observe(): Flow<AiSetup> = setup

    override suspend fun save(provider: AiProvider, credentials: ProviderCredentials) = write {
        preferences.edit {
            putString(provider.keyOf(SUFFIX_KEY), cipher.encrypt(credentials.apiKey.value))
            putString(provider.keyOf(SUFFIX_MODEL), credentials.model)
            putString(provider.keyOf(SUFFIX_URL), credentials.baseUrl)
            // Renseigner une cle sans s'en servir n'est jamais ce qu'on voulait faire.
            putString(ACTIVE, provider.name)
        }
    }

    override suspend fun forget(provider: AiProvider) = write {
        preferences.edit {
            remove(provider.keyOf(SUFFIX_KEY))
            remove(provider.keyOf(SUFFIX_MODEL))
            remove(provider.keyOf(SUFFIX_URL))
            // Effacer le fournisseur actif n'en laisse aucun.
            if (preferences.getString(ACTIVE, null) == provider.name) remove(ACTIVE)
        }
    }

    override suspend fun activate(provider: AiProvider) = write {
        // On n'active qu'un fournisseur renseigne.
        if (provider in setup.value.credentials) preferences.edit { putString(ACTIVE, provider.name) }
    }

    override suspend fun current(): AiConfiguration? = setup.value.activeConfiguration()

    /** Écrit hors du fil principal, puis relit : le flux montre ce que le disque contient. */
    private suspend fun write(block: () -> Unit) = withContext(dispatchers.io) {
        block()
        setup.value = preferences.readSetup(cipher)
    }
}

/**
 * L'état relu. Un fournisseur dont la clé ne se déchiffre plus est absent, pas présent avec
 * une clé vide (qui partirait en `401`).
 */
private fun SharedPreferences.readSetup(cipher: SecretCipher): AiSetup {
    val credentials = AiProvider.entries.mapNotNull { provider ->
        val stored = getString(provider.keyOf(SUFFIX_KEY), null) ?: return@mapNotNull null
        val apiKey = cipher.decrypt(stored) ?: return@mapNotNull null
        provider to ProviderCredentials(
            apiKey = ApiKey(apiKey),
            model = getString(provider.keyOf(SUFFIX_MODEL), null).orEmpty(),
            baseUrl = getString(provider.keyOf(SUFFIX_URL), null) ?: provider.defaultBaseUrl,
        )
    }.toMap()

    val active = getString(ACTIVE, null)?.let { name -> AiProvider.entries.firstOrNull { it.name == name } }
    return AiSetup(active = active.takeIf { it in credentials }, credentials = credentials)
}

/** Préfixée par le nom de l'énumération : un fournisseur retiré laisse des entrées ignorées. */
private fun AiProvider.keyOf(suffix: String) = "$name.$suffix"

private const val ACTIVE = "active"
private const val SUFFIX_KEY = "key"
private const val SUFFIX_MODEL = "model"
private const val SUFFIX_URL = "url"
