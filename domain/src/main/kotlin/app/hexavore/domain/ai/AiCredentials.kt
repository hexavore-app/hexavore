package app.hexavore.domain.ai

import kotlinx.coroutines.flow.Flow

/**
 * Ce que l'utilisateur a renseigné pour **un** fournisseur, rangé sous ce fournisseur dans
 * [AiSetup].
 */
data class ProviderCredentials(val apiKey: ApiKey, val model: String, val baseUrl: String)

/**
 * Ce qui est renseigné, et lequel sert. Lu défensivement : un `active` sans identifiants se
 * lit « aucun fournisseur utilisable ».
 */
data class AiSetup(val active: AiProvider? = null, val credentials: Map<AiProvider, ProviderCredentials> = emptyMap())

/**
 * La configuration utilisable, s'il y en a une. Seul endroit qui relie [AiCredentials] à
 * [AiSettings].
 */
fun AiSetup.activeConfiguration(): AiConfiguration? {
    val provider = active ?: return null
    return credentials[provider]?.let {
        AiConfiguration(
            provider = provider,
            apiKey = it.apiKey,
            model = it.model,
            baseUrl = it.baseUrl,
            // Des que le fournisseur sait appeler des outils : eteinte, l'analyse rend des
            // lignes que le catalogue n'a pas rejointes.
            deepAnalysis = provider.tooling,
        )
    }
}

/**
 * Lire et écrire ce que l'utilisateur a configuré. [AiSettings] n'en expose que la
 * configuration active ; une seule classe implémente les deux. La clé se relit, pour la
 * vérifier sans la recoller.
 */
interface AiCredentials {
    fun observe(): Flow<AiSetup>

    /** Enregistre et **rend ce fournisseur actif**. */
    suspend fun save(provider: AiProvider, credentials: ProviderCredentials)

    /** Efface la clé de ce fournisseur. S'il était actif, plus rien ne l'est. */
    suspend fun forget(provider: AiProvider)

    /** Choisit lequel sert, parmi ceux qui sont renseignés. */
    suspend fun activate(provider: AiProvider)
}
