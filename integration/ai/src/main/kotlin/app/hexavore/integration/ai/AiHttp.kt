package app.hexavore.integration.ai

import app.hexavore.domain.ai.AiError
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.EstimationOutcome
import app.hexavore.domain.ai.RecognitionOutcome
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Le client HTTP des fournisseurs d'IA, hors du module Hilt : le test monte exactement la
 * même pile, intercepteur de redaction compris. Une seule pile pour tous les fournisseurs.
 */
internal fun aiClient(log: NetworkLog, exchanges: Interceptor): OkHttpClient = OkHttpClient.Builder()
    // Soixante secondes de lecture (une analyse d'image est lente) ; la connexion se juge
    // vite.
    .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    .addInterceptor(RedactionInterceptor(log))
    // Apres celui qui expurge, au plus pres de l'appel : il lit ce que le fournisseur a
    // vraiment rendu.
    .addInterceptor(exchanges)
    .build()

internal fun anthropicApi(client: OkHttpClient): AnthropicApi = Retrofit.Builder()
    // Une base de facade : chaque appel porte son URL complete (l'utilisateur a pu la
    // changer).
    .baseUrl(AiProvider.ANTHROPIC.defaultBaseUrl)
    .client(client)
    .addConverterFactory(AI_JSON.asConverterFactory(JSON_MEDIA_TYPE.toMediaType()))
    .build()
    .create(AnthropicApi::class.java)

/** Le même client, l'interface Gemini. Base de façade, comme pour Anthropic. */
internal fun geminiApi(client: OkHttpClient): GeminiApi = Retrofit.Builder()
    .baseUrl(AiProvider.GEMINI.defaultBaseUrl)
    .client(client)
    .addConverterFactory(AI_JSON.asConverterFactory(JSON_MEDIA_TYPE.toMediaType()))
    .build()
    .create(GeminiApi::class.java)

/**
 * L'interface des quatre fournisseurs `chat/completions`. Base de façade : le
 * « compatible » n'a pas d'adresse par défaut.
 */
internal fun openAiApi(client: OkHttpClient): OpenAiApi = Retrofit.Builder()
    .baseUrl(AiProvider.OPENAI.defaultBaseUrl)
    .client(client)
    .addConverterFactory(AI_JSON.asConverterFactory(JSON_MEDIA_TYPE.toMediaType()))
    .build()
    .create(OpenAiApi::class.java)

/**
 * `encodeDefaults` : sans lui, `"type": "base64"` et `"type": "json_schema"` (des valeurs
 * par défaut) disparaissent du corps, et le fournisseur rend un `400`.
 * `ignoreUnknownKeys` : une réponse gagne des champs sans prévenir.
 */
internal val AI_JSON = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true

    /**
     * Sans quoi `encodeDefaults` ecrit aussi les `null` : chaque part Gemini partait avec
     * `"text":null` a cote de son image.
     */
    explicitNulls = false
}

private const val CONNECT_TIMEOUT_SECONDS = 10L
private const val READ_TIMEOUT_SECONDS = 60L
private const val JSON_MEDIA_TYPE = "application/json"

/**
 * Une panne réseau réduite à son issue, la pile perdue exprès : le détail technique
 * s'arrête ici.
 */
internal fun IOException.reducedTo(error: AiError): RecognitionOutcome = RecognitionOutcome.Failed(error)

/** La même réduction pour l'estimation : deux types scellés distincts. */
internal fun IOException.estimationReducedTo(error: AiError): EstimationOutcome = EstimationOutcome.Failed(error)
