package app.hexavore.integration.ai.di

import app.hexavore.domain.ai.AiExchangeLog
import app.hexavore.domain.time.Clock
import app.hexavore.integration.ai.AnthropicApi
import app.hexavore.integration.ai.ExchangeInterceptor
import app.hexavore.integration.ai.GeminiApi
import app.hexavore.integration.ai.NetworkLog
import app.hexavore.integration.ai.OpenAiApi
import app.hexavore.integration.ai.aiClient
import app.hexavore.integration.ai.anthropicApi
import app.hexavore.integration.ai.geminiApi
import app.hexavore.integration.ai.openAiApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import javax.inject.Named
import javax.inject.Singleton

/**
 * Le transport des fournisseurs d'IA : un client, trois interfaces (trois protocoles). Les
 * ports et la fabrique sont dans [AiModule].
 */
@Module
@InstallIn(SingletonComponent::class)
internal object AiHttpModule {
    /**
     * L'intercepteur qui note les echanges, toujours branche : le journal decide de ce
     * qu'il garde.
     */
    @Provides
    @Singleton
    @Named(AI_EXCHANGES)
    fun exchanges(log: AiExchangeLog, clock: Clock): Interceptor = ExchangeInterceptor(log, clock)

    @Provides
    @Singleton
    @Named(AI_CLIENT)
    fun client(log: NetworkLog, @Named(AI_EXCHANGES) exchanges: Interceptor): OkHttpClient = aiClient(log, exchanges)

    @Provides
    @Singleton
    fun anthropic(@Named(AI_CLIENT) client: OkHttpClient): AnthropicApi = anthropicApi(client)

    @Provides
    @Singleton
    fun gemini(@Named(AI_CLIENT) client: OkHttpClient): GeminiApi = geminiApi(client)

    @Provides
    @Singleton
    fun openAi(@Named(AI_CLIENT) client: OkHttpClient): OpenAiApi = openAiApi(client)

    /** Les trois interfaces, en un objet (seuil de paramètres). */
    @Provides
    @Singleton
    fun apis(anthropic: AnthropicApi, gemini: GeminiApi, openAi: OpenAiApi) = AiApis(anthropic, gemini, openAi)
}

/** Les trois protocoles que les six fournisseurs se partagent. */
internal data class AiApis(val anthropic: AnthropicApi, val gemini: GeminiApi, val openAi: OpenAiApi)

/**
 * Le qualificatif qui sépare ce client de celui d'Open Food Facts : délais et intercepteurs
 * différents.
 */
internal const val AI_CLIENT = "ai"

/** Ce qui distingue l'intercepteur de mise au point de tout autre `Interceptor` du graphe. */
internal const val AI_EXCHANGES = "ai-exchanges"
