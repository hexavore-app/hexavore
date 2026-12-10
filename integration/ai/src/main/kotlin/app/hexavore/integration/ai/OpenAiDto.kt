package app.hexavore.integration.ai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Le corps d'un appel à `/v1/chat/completions`, le format partagé par quatre fournisseurs
 * et les relais. La consigne système est un message.
 */
@Serializable
internal data class OpenAiRequest(
    val model: String,
    val messages: List<OpenAiMessage>,
    @SerialName("response_format") val responseFormat: OpenAiResponseFormat,
    @SerialName("max_completion_tokens") val maxCompletionTokens: Int,
)

/**
 * Un message : du texte, ou une liste de parties dès qu'une image s'y joint
 * ([OpenAiContent]).
 */
@Serializable
internal data class OpenAiMessage(val role: String, val content: OpenAiContent)

/** Du texte, ou des parties. Sérialisé en chaîne ou en tableau selon le cas. */
@Serializable(with = OpenAiContentSerializer::class)
internal sealed interface OpenAiContent {
    @JvmInline
    value class Text(val value: String) : OpenAiContent

    @JvmInline
    value class Parts(val value: List<OpenAiPart>) : OpenAiContent
}

/** Du texte ou une image ; `type` porte le discriminant. */
@Serializable
internal data class OpenAiPart(
    val type: String,
    val text: String? = null,
    @SerialName("image_url") val imageUrl: OpenAiImageUrl? = null,
)

/** L'image en URI `data:` : la photo n'est publiée nulle part. */
@Serializable
internal data class OpenAiImageUrl(val url: String)

/**
 * La seule différence entre les quatre : OpenAI accepte un schéma, les autres `json_object`
 * (le prompt porte alors la forme).
 */
@Serializable
internal data class OpenAiResponseFormat(
    val type: String,
    @SerialName("json_schema") val jsonSchema: OpenAiJsonSchema? = null,
)

@Serializable
internal data class OpenAiJsonSchema(val name: String, val schema: JsonObject, val strict: Boolean = true)

@Serializable
internal data class OpenAiResponse(val choices: List<OpenAiChoice> = emptyList(), val usage: OpenAiUsage? = null)

/**
 * Un choix. [finishReason] `length` (tronqué) ou `content_filter` (refusé) n'est pas une
 * réponse illisible.
 */
@Serializable
internal data class OpenAiChoice(
    val message: OpenAiResponseMessage? = null,
    @SerialName("finish_reason") val finishReason: String? = null,
)

@Serializable
internal data class OpenAiResponseMessage(val content: String? = null)

@Serializable
internal data class OpenAiUsage(
    @SerialName("prompt_tokens") val promptTokens: Int = 0,
    @SerialName("completion_tokens") val completionTokens: Int = 0,
)
