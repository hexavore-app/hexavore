package app.hexavore.integration.ai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Le corps d'un appel à `/v1/messages`. Ni `temperature`, ni `top_p`, ni `top_k` : ils
 * rendent un `400` sur les modèles actuels. Pas de `thinking` : voir [AnthropicRecognizer].
 */
@Serializable
internal data class AnthropicRequest(
    val model: String,
    /**
     * Le plafond porte sur le raisonnement et la réponse : trop bas, le JSON arrive
     * tronqué.
     */
    @SerialName("max_tokens") val maxTokens: Int,
    val system: String,
    /**
     * `null` en mode approfondi : rien ne dit que la sortie forcée se combine avec les
     * outils.
     */
    @SerialName("output_config") val outputConfig: OutputConfig? = null,
    val messages: List<AnthropicMessage>,
    /** Les deux outils, en mode approfondi seulement. */
    val tools: List<AnthropicTool>? = null,
    @SerialName("tool_choice") val toolChoice: ToolChoice? = null,
)

/** Un outil déclaré : son nom, ce qu'il fait, et la forme de ses arguments. */
@Serializable
internal data class AnthropicTool(
    val name: String,
    val description: String,
    @SerialName("input_schema") val inputSchema: JsonObject,
)

/** Un seul appel d'outil par tour (`disable_parallel_tool_use`). */
@Serializable
internal data class ToolChoice(
    val type: String = "auto",
    @SerialName("disable_parallel_tool_use") val disableParallelToolUse: Boolean = true,
)

/**
 * L'effort et la forme de la réponse. Sans effort pour un modèle qui n'en connaît pas
 * ([effortFor]).
 */
@Serializable
internal data class OutputConfig(val effort: String?, val format: OutputFormat)

/**
 * La sortie structurée : la réponse est du texte, lu par le parseur commun (un outil forcé
 * la rendrait dans `tool_use.input`).
 */
@Serializable
internal data class OutputFormat(val type: String = "json_schema", val schema: JsonObject)

/** Un message du fil, en JSON brut : un tour du modèle repart tel quel (voir `Verbatim.kt`). */
@Serializable
internal data class AnthropicMessage(val role: String, val content: List<JsonObject>)

/** Un bloc envoyé. Le discriminant `type` de `kotlinx.serialization` est celui de l'API. */
@Serializable
internal sealed interface ContentBlock

@Serializable
@SerialName("text")
internal data class TextBlock(val text: String) : ContentBlock

@Serializable
@SerialName("image")
internal data class ImageBlock(val source: ImageSource) : ContentBlock

/** Ce que l'outil a répondu, rattaché à l'appel par son identifiant. */
@Serializable
@SerialName("tool_result")
internal data class ToolResultBlock(@SerialName("tool_use_id") val toolUseId: String, val content: String) :
    ContentBlock

@Serializable
internal data class ImageSource(
    val type: String = "base64",
    @SerialName("media_type") val mediaType: String = "image/jpeg",
    val data: String,
)

/**
 * Ce que l'API rend, en JSON brut : un bloc de raisonnement porte une signature à renvoyer
 * intacte. On décode [ResponseBlock] pour lire seulement.
 */
@Serializable
internal data class AnthropicResponse(
    val content: List<JsonObject> = emptyList(),
    @SerialName("stop_reason") val stopReason: String? = null,
    val usage: AnthropicUsage? = null,
)

/** La lecture d'un bloc reçu, jamais ce qu'on renvoie. */
@Serializable
internal data class ResponseBlock(
    val type: String,
    val text: String? = null,
    /** Les trois champs d'un `tool_use`. Absents partout ailleurs, donc facultatifs. */
    val id: String? = null,
    val name: String? = null,
    val input: JsonObject? = null,
)

@Serializable
internal data class AnthropicUsage(
    @SerialName("input_tokens") val inputTokens: Int = 0,
    @SerialName("output_tokens") val outputTokens: Int = 0,
)
