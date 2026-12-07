package app.hexavore.integration.ai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Le corps d'un appel à `generateContent` : des `contents` et des `parts`, la consigne
 * système à part.
 */
@Serializable
internal data class GeminiRequest(
    /** Du JSON brut : un contenu du modèle repart tel quel (voir `Verbatim.kt`). */
    val contents: List<JsonObject>,
    @SerialName("systemInstruction") val systemInstruction: GeminiContent,
    /**
     * `null` en mode approfondi : rien ne dit que la sortie forcée se combine avec les
     * outils.
     */
    @SerialName("generationConfig") val generationConfig: GeminiGenerationConfig? = null,
    /** Les deux outils, en mode approfondi seulement. */
    val tools: List<GeminiTool>? = null,
    @SerialName("toolConfig") val toolConfig: GeminiToolConfig? = null,
)

/** Un outil, enveloppé dans des déclarations (un niveau de plus qu'Anthropic). */
@Serializable
internal data class GeminiTool(@SerialName("functionDeclarations") val functionDeclarations: List<GeminiFunction>)

@Serializable
internal data class GeminiFunction(val name: String, val description: String, val parameters: JsonObject)

/** Le pendant de `tool_choice` : `AUTO` laisse décider, et un seul appel par tour. */
@Serializable
internal data class GeminiToolConfig(
    @SerialName("functionCallingConfig") val functionCallingConfig: GeminiFunctionCalling = GeminiFunctionCalling(),
)

@Serializable
internal data class GeminiFunctionCalling(val mode: String = "AUTO")

@Serializable
internal data class GeminiContent(val parts: List<GeminiPart>, val role: String? = null)

/**
 * Du texte ou une image, jamais les deux : Gemini distingue les parts par le champ présent.
 * `explicitNulls = false` dans [AI_JSON] empêche le champ vide de partir.
 */
@Serializable
internal data class GeminiPart(
    val text: String? = null,
    @SerialName("inlineData") val inlineData: GeminiInlineData? = null,
    /** L'appel que le modèle a fait, et qu'on rejoue tel quel dans l'historique. */
    @SerialName("functionCall") val functionCall: GeminiFunctionCall? = null,
    /** Ce que l'outil a répondu. Porté par un contenu de rôle `user`, comme la question. */
    @SerialName("functionResponse") val functionResponse: GeminiFunctionResponse? = null,
)

@Serializable
internal data class GeminiFunctionCall(val name: String, val args: JsonObject = JsonObject(emptyMap()))

/** La réponse d'un outil : un objet, pas une chaîne. */
@Serializable
internal data class GeminiFunctionResponse(val name: String, val response: JsonObject)

@Serializable
internal data class GeminiInlineData(@SerialName("mimeType") val mimeType: String = "image/jpeg", val data: String)

/**
 * `responseMimeType` et `responseSchema` : le premier seul rend un JSON sans forme
 * garantie. Pas de `temperature`.
 */
@Serializable
internal data class GeminiGenerationConfig(
    @SerialName("responseMimeType") val responseMimeType: String = "application/json",
    @SerialName("responseSchema") val responseSchema: JsonObject,
    @SerialName("maxOutputTokens") val maxOutputTokens: Int,
)

@Serializable
internal data class GeminiResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
    @SerialName("usageMetadata") val usageMetadata: GeminiUsage? = null,
)

/** Une réponse candidate. Un [finishReason] autre que `STOP` dit pourquoi il n'y a rien. */
@Serializable
internal data class GeminiCandidate(
    /** Brut : les parts d'un appel d'outil portent une signature de pensée à renvoyer. */
    val content: JsonObject? = null,
    @SerialName("finishReason") val finishReason: String? = null,
)

@Serializable
internal data class GeminiUsage(
    @SerialName("promptTokenCount") val promptTokenCount: Int = 0,
    @SerialName("candidatesTokenCount") val candidatesTokenCount: Int = 0,
)
