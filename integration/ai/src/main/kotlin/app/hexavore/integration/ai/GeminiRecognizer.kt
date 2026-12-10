package app.hexavore.integration.ai

import app.hexavore.domain.ai.AiConfiguration
import app.hexavore.domain.ai.AiError
import app.hexavore.domain.ai.CatalogueTool
import app.hexavore.domain.ai.EstimationOutcome
import app.hexavore.domain.ai.RecognitionInput
import app.hexavore.domain.ai.RecognitionOutcome
import app.hexavore.domain.ai.TokenUsage
import app.hexavore.domain.concurrency.DispatcherProvider
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Base64

/**
 * Google Gemini. Diffère d'Anthropic : modèle dans l'URL, clé dans un autre en-tête,
 * consigne à part, schéma sans `additionalProperties`. Partage le prompt, le schéma, le
 * parseur, la pile HTTP.
 */
internal class GeminiRecognizer(
    private val api: GeminiApi,
    private val prompts: AiPrompts,
    private val dispatchers: DispatcherProvider,
) : ProviderRecognizer {
    override suspend fun recognize(input: RecognitionInput, configuration: AiConfiguration): RecognitionOutcome =
        withContext(dispatchers.io) {
            try {
                api
                    .generateContent(
                        configuration.geminiEndpoint(),
                        configuration.apiKey.value,
                        configuration.geminiRequest(input, prompts.extract),
                    )
                    .toGeminiOutcome()
            } catch (timeout: SocketTimeoutException) {
                // Avant `IOException`, dont elle herite.
                timeout.reducedTo(AiError.Timeout)
            } catch (offline: IOException) {
                offline.reducedTo(AiError.NoNetwork)
            }
        }

    override suspend fun deepRecognize(
        input: RecognitionInput,
        configuration: AiConfiguration,
        catalogue: CatalogueTool,
    ): RecognitionOutcome = withContext(dispatchers.io) {
        try {
            api.deepRecognize(input, configuration, prompts.deep, catalogue)
        } catch (timeout: SocketTimeoutException) {
            timeout.reducedTo(AiError.Timeout)
        } catch (offline: IOException) {
            offline.reducedTo(AiError.NoNetwork)
        }
    }

    override suspend fun estimate(labels: List<String>, configuration: AiConfiguration): EstimationOutcome =
        withContext(dispatchers.io) {
            try {
                api
                    .generateContent(
                        configuration.geminiEndpoint(),
                        configuration.apiKey.value,
                        configuration.geminiEstimateRequest(labels, prompts.estimate),
                    )
                    .toGeminiEstimation()
            } catch (timeout: SocketTimeoutException) {
                timeout.estimationReducedTo(AiError.Timeout)
            } catch (offline: IOException) {
                offline.estimationReducedTo(AiError.NoNetwork)
            }
        }
}

private fun AiConfiguration.geminiEstimateRequest(labels: List<String>, prompt: SystemPrompt) = GeminiRequest(
    contents = listOf(GeminiContent(role = "user", parts = listOf(GeminiPart(text = labels.asRequest()))).asJson()),
    systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = prompt.text()))),
    generationConfig = GeminiGenerationConfig(
        responseSchema = GEMINI_ESTIMATION_SCHEMA,
        maxOutputTokens = GEMINI_MAX_TOKENS,
    ),
)

private fun Response<GeminiResponse>.toGeminiEstimation(): EstimationOutcome {
    val candidate = body()?.candidates?.firstOrNull()
    return when {
        !isSuccessful -> EstimationOutcome.Failed(geminiError())
        candidate == null -> EstimationOutcome.Failed(AiError.Unparseable)
        else -> parseEstimation(candidate.text(), body()?.usageMetadata?.toDomain())
    }
}

/** `…/v1beta/models/{modèle}:generateContent`. Le `:` fait partie du chemin. */
private fun AiConfiguration.geminiEndpoint(): String =
    baseUrl.trimEnd('/') + "/v1beta/models/" + model + ":generateContent"

private fun AiConfiguration.geminiRequest(input: RecognitionInput, prompt: SystemPrompt) = GeminiRequest(
    contents = listOf(GeminiContent(role = "user", parts = input.geminiParts()).asJson()),
    systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = prompt.text()))),
    generationConfig = GeminiGenerationConfig(responseSchema = GEMINI_SCHEMA, maxOutputTokens = GEMINI_MAX_TOKENS),
)

/** L'image d'abord, puis la consigne. */
private fun RecognitionInput.geminiParts(): List<GeminiPart> = when (this) {
    is RecognitionInput.Photo -> listOf(
        GeminiPart(inlineData = GeminiInlineData(data = Base64.getEncoder().encodeToString(jpeg))),
        GeminiPart(text = note?.let { "$GEMINI_PHOTO_REQUEST\n\n$it" } ?: GEMINI_PHOTO_REQUEST),
    )

    is RecognitionInput.Text -> listOf(GeminiPart(text = description))
}

private fun Response<GeminiResponse>.toGeminiOutcome(): RecognitionOutcome {
    val candidate = body()?.candidates?.firstOrNull()
    return when {
        !isSuccessful -> RecognitionOutcome.Failed(geminiError())
        candidate == null -> RecognitionOutcome.Failed(AiError.Unparseable)
        candidate.finishReason != null && candidate.finishReason != STOP ->
            RecognitionOutcome.Failed(AiError.NothingRecognized)

        else -> parseRecognition(candidate.text(), body()?.usageMetadata?.toDomain())
    }
}

/**
 * Un arrêt autre que `STOP` (`SAFETY`, `RECITATION`, `MAX_TOKENS`) n'est pas une réponse
 * illisible.
 */
private fun GeminiCandidate.text(): String = content
    ?.asGeminiContent()
    ?.parts
    ?.mapNotNull { it.text }
    ?.joinToString(separator = "")
    .orEmpty()

internal fun GeminiUsage.toDomain() = TokenUsage(input = promptTokenCount, output = candidatesTokenCount)

/** Les codes de Google. `400` sert aussi à refuser un champ : il garde le corps de l'erreur. */
internal fun Response<GeminiResponse>.geminiError(): AiError = when (code()) {
    GEMINI_UNAUTHORIZED, GEMINI_FORBIDDEN -> AiError.InvalidKey
    GEMINI_TOO_MANY_REQUESTS -> AiError.QuotaExceeded
    // Le code des modeles gratuits aux heures de pointe : rien a voir avec la cle.
    GEMINI_UNAVAILABLE -> AiError.ProviderBusy
    else -> AiError.Server(code(), geminiDetail())
}

private fun Response<GeminiResponse>.geminiDetail(): String? =
    runCatching { errorBody()?.string() }.getOrNull()?.trim()?.take(GEMINI_DETAIL_LIMIT)?.takeIf { it.isNotEmpty() }

/** Gemini refuse `additionalProperties` : son sous-ensemble de schéma ne le connaît pas. */
private val GEMINI_SCHEMA: JsonObject = recognitionSchema(strict = false)

/** Meme refus du mot-cle pour l'estimation : c'est le sous-ensemble qui est etroit, pas le schema. */
private val GEMINI_ESTIMATION_SCHEMA: JsonObject = estimationSchema(strict = false)

private const val GEMINI_MAX_TOKENS = 4096
private const val STOP = "STOP"
private const val GEMINI_UNAUTHORIZED = 401
private const val GEMINI_FORBIDDEN = 403
private const val GEMINI_TOO_MANY_REQUESTS = 429
private const val GEMINI_UNAVAILABLE = 503
private const val GEMINI_DETAIL_LIMIT = 400
private const val GEMINI_PHOTO_REQUEST = "Analyse ce repas."
