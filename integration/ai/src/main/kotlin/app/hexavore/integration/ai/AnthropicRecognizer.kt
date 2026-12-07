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
 * Anthropic. Le raisonnement reste actif ([EFFORT] l'économise : le couper est déconseillé
 * sur ces modèles). Pas de `temperature` (`400`) ; [MAX_TOKENS] couvre raisonnement et
 * réponse. Un refus des classificateurs est un `200` sans contenu :
 * [AiError.NothingRecognized], pas `Unparseable`.
 */
internal class AnthropicRecognizer(
    private val api: AnthropicApi,
    private val prompts: AiPrompts,
    private val dispatchers: DispatcherProvider,
) : ProviderRecognizer {
    override suspend fun recognize(input: RecognitionInput, configuration: AiConfiguration): RecognitionOutcome =
        withContext(dispatchers.io) {
            try {
                api
                    .messages(
                        configuration.endpoint(),
                        configuration.apiKey.value,
                        configuration.request(input, prompts.extract),
                    )
                    .toOutcome()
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
                    .messages(
                        configuration.endpoint(),
                        configuration.apiKey.value,
                        configuration.estimateRequest(labels, prompts.estimate),
                    )
                    .toEstimation()
            } catch (timeout: SocketTimeoutException) {
                timeout.estimationReducedTo(AiError.Timeout)
            } catch (offline: IOException) {
                offline.estimationReducedTo(AiError.NoNetwork)
            }
        }
}

/** Les libellés, un par ligne. */
private fun AiConfiguration.estimateRequest(labels: List<String>, prompt: SystemPrompt) = AnthropicRequest(
    model = model,
    maxTokens = MAX_TOKENS,
    system = prompt.text(),
    outputConfig = OutputConfig(effort = effortFor(model), format = OutputFormat(schema = ESTIMATION_SCHEMA)),
    messages = listOf(AnthropicMessage(role = "user", content = listOf(TextBlock(labels.asRequest()).asJson()))),
)

private fun Response<AnthropicResponse>.toEstimation(): EstimationOutcome {
    val body = body()
    return when {
        !isSuccessful -> EstimationOutcome.Failed(toAiError())
        body == null -> EstimationOutcome.Failed(AiError.Unparseable)
        else -> parseEstimation(body.text(), body.usage?.toDomain())
    }
}

/** L'adresse complète, que la base finisse par une barre oblique ou non. */
internal fun AiConfiguration.endpoint(): String = baseUrl.trimEnd('/') + "/v1/messages"

private fun AiConfiguration.request(input: RecognitionInput, prompt: SystemPrompt) = AnthropicRequest(
    model = model,
    maxTokens = MAX_TOKENS,
    system = prompt.text(),
    outputConfig = OutputConfig(effort = effortFor(model), format = OutputFormat(schema = RECOGNITION_SCHEMA)),
    messages = listOf(AnthropicMessage(role = "user", content = input.blocks().map { it.asJson() })),
)

/** L'image d'abord, puis la consigne et la note de l'utilisateur. */
internal fun RecognitionInput.blocks(): List<ContentBlock> = when (this) {
    is RecognitionInput.Photo -> listOf(
        ImageBlock(ImageSource(data = Base64.getEncoder().encodeToString(jpeg))),
        TextBlock(note?.let { "$PHOTO_REQUEST\n\n$it" } ?: PHOTO_REQUEST),
    )

    is RecognitionInput.Text -> listOf(TextBlock(description))
}

private fun Response<AnthropicResponse>.toOutcome(): RecognitionOutcome {
    val body = body()
    return when {
        !isSuccessful -> RecognitionOutcome.Failed(toAiError())
        body == null -> RecognitionOutcome.Failed(AiError.Unparseable)
        body.stopReason == REFUSAL -> RecognitionOutcome.Failed(AiError.NothingRecognized)
        else -> parseRecognition(body.text(), body.usage?.toDomain())
    }
}

/** Tous les blocs de texte recollés : un bloc de raisonnement vide précède le texte. */
private fun AnthropicResponse.text(): String = content
    .mapNotNull { it.asResponseBlock() }
    .filter { it.type == TEXT_BLOCK }
    .mapNotNull { it.text }
    .joinToString(separator = "")

internal fun AnthropicUsage.toDomain() = TokenUsage(input = inputTokens, output = outputTokens)

/**
 * Le code HTTP traduit. `402` rejoint le quota. Seul `Server`, le fourre-tout, joint le
 * corps de l'erreur, pour diagnostiquer.
 */
internal fun Response<AnthropicResponse>.toAiError(): AiError = when (code()) {
    UNAUTHORIZED, FORBIDDEN -> AiError.InvalidKey
    PAYMENT_REQUIRED, TOO_MANY_REQUESTS -> AiError.QuotaExceeded
    // Le `529` d'Anthropic et le `503` : le meme embouteillage.
    SERVICE_UNAVAILABLE, OVERLOADED -> AiError.ProviderBusy
    else -> AiError.Server(code(), detail())
}

/** Ce que le fournisseur a écrit, borné. `errorBody()` ne se lit qu'une fois et peut jeter. */
private fun Response<AnthropicResponse>.detail(): String? =
    runCatching { errorBody()?.string() }.getOrNull()?.trim()?.take(DETAIL_LIMIT)?.takeIf { it.isNotEmpty() }

/** Large exprès : le plafond couvre le raisonnement autant que la réponse. */
private const val MAX_TOKENS = 4096

internal const val TEXT_BLOCK = "text"
private const val REFUSAL = "refusal"

private const val UNAUTHORIZED = 401
private const val PAYMENT_REQUIRED = 402
private const val FORBIDDEN = 403
private const val TOO_MANY_REQUESTS = 429
private const val SERVICE_UNAVAILABLE = 503
private const val OVERLOADED = 529

/** Assez pour la phrase du fournisseur, pas assez pour une page d erreur entiere. */
private const val DETAIL_LIMIT = 400

private const val PHOTO_REQUEST = "Analyse ce repas."

/** Anthropic exige `additionalProperties: false` dans sa sortie structurée. */
private val RECOGNITION_SCHEMA: JsonObject = recognitionSchema(strict = true)

/** Meme exigence pour l'estimation : la sortie structuree d'Anthropic ferme ses objets. */
private val ESTIMATION_SCHEMA: JsonObject = estimationSchema(strict = true)
