package app.hexavore.integration.ai

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

/**
 * Un tour du modèle se rejoue tel quel, jamais reconstruit : les fournisseurs exigent de
 * revoir les signatures (de pensée chez Gemini, de raisonnement chez Anthropic) que nos
 * types ignorent. On décode pour lire ; seul ce qu'on fabrique passe par un type.
 */
internal fun ContentBlock.asJson(): JsonObject = AI_JSON.encodeToJsonElement<ContentBlock>(this).jsonObject

/** Le pendant, dans l'autre dialecte : un contenu qu'on fabrique, mis sous sa forme de fil. */
internal fun GeminiContent.asJson(): JsonObject = AI_JSON.encodeToJsonElement(this).jsonObject

/** La lecture d'un bloc reçu, ou `null` si sa forme surprend. */
internal fun JsonObject.asResponseBlock(): ResponseBlock? =
    runCatching { AI_JSON.decodeFromJsonElement<ResponseBlock>(this) }.getOrNull()

/** La même lecture, côté Gemini : les *parts* d'un contenu qu'on n'a pas fabriqué. */
internal fun JsonObject.asGeminiContent(): GeminiContent? =
    runCatching { AI_JSON.decodeFromJsonElement<GeminiContent>(this) }.getOrNull()

/** Le tour du modèle prêt à repartir : on ajoute le rôle s'il manque, sans rien retirer. */
internal fun JsonObject.asModelTurn(): JsonObject =
    if (containsKey(ROLE)) this else JsonObject(this + (ROLE to JsonPrimitive("model")))

private const val ROLE = "role"
