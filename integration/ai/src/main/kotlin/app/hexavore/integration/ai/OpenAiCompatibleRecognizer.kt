package app.hexavore.integration.ai

import app.hexavore.domain.ai.AiConfiguration
import app.hexavore.domain.ai.AiError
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
 * OpenAI, DeepSeek, Mistral, et tout ce qui parle `chat/completions` (une URL et un modèle
 * suffisent). La seule variation est [strictSchema], donnée par la fabrique : sans schéma
 * strict, c'est le prompt qui porte la forme. Ni température ni pénalités.
 */
internal class OpenAiCompatibleRecognizer(
    private val api: OpenAiApi,
    private val prompt: SystemPrompt,
    private val estimatePrompt: SystemPrompt,
    private val dispatchers: DispatcherProvider,
    private val strictSchema: Boolean,
) : ProviderRecognizer {
    override suspend fun recognize(input: RecognitionInput, configuration: AiConfiguration): RecognitionOutcome =
        withContext(dispatchers.io) {
            try {
                api
                    .chatCompletions(
                        configuration.chatEndpoint(),
                        BEARER + configuration.apiKey.value,
                        configuration.chatRequest(input, prompt, strictSchema),
                    )
                    .toChatOutcome()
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
                    .chatCompletions(
                        configuration.chatEndpoint(),
                        BEARER + configuration.apiKey.value,
                        configuration.chatEstimateRequest(labels, estimatePrompt, strictSchema),
                    )
                    .toChatEstimation()
            } catch (timeout: SocketTimeoutException) {
                timeout.estimationReducedTo(AiError.Timeout)
            } catch (offline: IOException) {
                offline.estimationReducedTo(AiError.NoNetwork)
            }
        }
}

private fun AiConfiguration.chatEstimateRequest(labels: List<String>, prompt: SystemPrompt, strictSchema: Boolean) =
    OpenAiRequest(
        model = model,
        messages = listOf(
            OpenAiMessage(role = SYSTEM_ROLE, content = OpenAiContent.Text(prompt.text())),
            OpenAiMessage(role = USER_ROLE, content = OpenAiContent.Text(labels.asRequest())),
        ),
        responseFormat = responseFormat(strictSchema, ESTIMATION_SCHEMA_NAME) { estimationSchema(strict = true) },
        maxCompletionTokens = CHAT_MAX_TOKENS,
    )

private fun Response<OpenAiResponse>.toChatEstimation(): EstimationOutcome {
    val choice = body()?.choices?.firstOrNull()
    return when {
        !isSuccessful -> EstimationOutcome.Failed(chatError())
        choice == null -> EstimationOutcome.Failed(AiError.Unparseable)
        else -> parseEstimation(choice.message?.content.orEmpty(), body()?.usage?.toChatUsage())
    }
}

/** `…/v1/chat/completions`, sans doubler un `/v1` déjà saisi. */
private fun AiConfiguration.chatEndpoint(): String {
    val base = baseUrl.trimEnd('/')
    return if (base.endsWith(VERSION_PATH)) base + CHAT_PATH else base + VERSION_PATH + CHAT_PATH
}

private fun AiConfiguration.chatRequest(input: RecognitionInput, prompt: SystemPrompt, strictSchema: Boolean) =
    OpenAiRequest(
        model = model,
        messages = listOf(
            OpenAiMessage(role = SYSTEM_ROLE, content = OpenAiContent.Text(prompt.text())),
            OpenAiMessage(role = USER_ROLE, content = input.chatContent()),
        ),
        responseFormat = responseFormat(strictSchema, SCHEMA_NAME) { recognitionSchema(strict = true) },
        maxCompletionTokens = CHAT_MAX_TOKENS,
    )

/** Le schéma quand le fournisseur le prend, « du JSON » sinon. `strict` va avec le schéma. */
private fun responseFormat(strictSchema: Boolean, name: String, schema: () -> JsonObject): OpenAiResponseFormat = when {
    strictSchema -> OpenAiResponseFormat(
        type = JSON_SCHEMA_FORMAT,
        jsonSchema = OpenAiJsonSchema(name = name, schema = schema()),
    )

    else -> OpenAiResponseFormat(type = JSON_OBJECT_FORMAT)
}

/** Une chaîne pour une description, un tableau avec une image (l'image d'abord). */
private fun RecognitionInput.chatContent(): OpenAiContent = when (this) {
    is RecognitionInput.Photo -> OpenAiContent.Parts(
        listOf(
            OpenAiPart(
                type = IMAGE_PART,
                imageUrl = OpenAiImageUrl(
                    JPEG_DATA_URI + Base64.getEncoder().encodeToString(jpeg),
                ),
            ),
            OpenAiPart(type = TEXT_PART, text = note?.let { "$CHAT_PHOTO_REQUEST\n\n$it" } ?: CHAT_PHOTO_REQUEST),
        ),
    )

    is RecognitionInput.Text -> OpenAiContent.Text(description)
}

private fun Response<OpenAiResponse>.toChatOutcome(): RecognitionOutcome {
    val choice = body()?.choices?.firstOrNull()
    return when {
        !isSuccessful -> RecognitionOutcome.Failed(chatError())
        choice == null -> RecognitionOutcome.Failed(AiError.Unparseable)
        choice.finishReason in INCOMPLETE_REASONS -> RecognitionOutcome.Failed(AiError.NothingRecognized)
        else -> parseRecognition(choice.message?.content.orEmpty(), body()?.usage?.toChatUsage())
    }
}

private fun OpenAiUsage.toChatUsage() = TokenUsage(input = promptTokens, output = completionTokens)

/**
 * Les codes, traduits. Le corps n'accompagne que le fourre-tout : un relais mal configuré
 * ne se dit que là.
 */
private fun Response<OpenAiResponse>.chatError(): AiError = when (code()) {
    CHAT_UNAUTHORIZED, CHAT_FORBIDDEN -> AiError.InvalidKey
    CHAT_PAYMENT_REQUIRED, CHAT_TOO_MANY_REQUESTS -> AiError.QuotaExceeded
    // L'embouteillage se lit partout pareil.
    CHAT_UNAVAILABLE, CHAT_OVERLOADED -> AiError.ProviderBusy
    else -> AiError.Server(code(), chatDetail())
}

private fun Response<OpenAiResponse>.chatDetail(): String? =
    runCatching { errorBody()?.string() }.getOrNull()?.trim()?.take(CHAT_DETAIL_LIMIT)?.takeIf { it.isNotEmpty() }

/**
 * Une réponse tronquée (`length`) ou refusée (`content_filter`) n'est pas une réponse
 * illisible.
 */
private val INCOMPLETE_REASONS = setOf("length", "content_filter")

private const val BEARER = "Bearer "
private const val VERSION_PATH = "/v1"
private const val CHAT_PATH = "/chat/completions"
private const val SYSTEM_ROLE = "system"
private const val USER_ROLE = "user"
private const val TEXT_PART = "text"
private const val IMAGE_PART = "image_url"
private const val JPEG_DATA_URI = "data:image/jpeg;base64,"
private const val JSON_SCHEMA_FORMAT = "json_schema"
private const val JSON_OBJECT_FORMAT = "json_object"
private const val SCHEMA_NAME = "recognition"
private const val ESTIMATION_SCHEMA_NAME = "estimation"
private const val CHAT_MAX_TOKENS = 4096
private const val CHAT_UNAUTHORIZED = 401
private const val CHAT_PAYMENT_REQUIRED = 402
private const val CHAT_FORBIDDEN = 403
private const val CHAT_TOO_MANY_REQUESTS = 429
private const val CHAT_UNAVAILABLE = 503
private const val CHAT_OVERLOADED = 529
private const val CHAT_DETAIL_LIMIT = 400
private const val CHAT_PHOTO_REQUEST = "Analyse ce repas."
