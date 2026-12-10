package app.hexavore.integration.ai

import app.hexavore.domain.ai.AiError
import app.hexavore.domain.ai.EstimatedFood
import app.hexavore.domain.ai.EstimatedUnit
import app.hexavore.domain.ai.EstimationOutcome
import app.hexavore.domain.ai.Recognition
import app.hexavore.domain.ai.RecognitionOutcome
import app.hexavore.domain.ai.RecognizedItem
import app.hexavore.domain.ai.TokenUsage
import app.hexavore.domain.nutrition.NutrientValues
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * La réponse du modèle ramenée à des lignes. Même avec une sortie structurée, un modèle
 * entoure ou tronque son JSON, et tous les fournisseurs n'appliquent pas le schéma. Jamais
 * de succès vide : [AiError.NothingRecognized].
 */
internal fun parseRecognition(raw: String, usage: TokenUsage? = null): RecognitionOutcome {
    val items = balancedBlocks(raw)
        .mapNotNull { block -> runCatching { Tolerant.parseToJsonElement(block) }.getOrNull() }
        .mapNotNull { it.firstArray() }
        .firstOrNull()
        ?.mapNotNull { it.toItemOrNull() }
        ?: return RecognitionOutcome.Failed(AiError.Unparseable)

    return if (items.isEmpty()) {
        RecognitionOutcome.Failed(AiError.NothingRecognized)
    } else {
        RecognitionOutcome.Recognized(Recognition(items, usage))
    }
}

/**
 * Tolérant : un champ ajouté (`ignoreUnknownKeys`), un `null` (`coerceInputValues`), des
 * guillemets manquants (`isLenient`).
 */
private val Tolerant = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    isLenient = true
}

/**
 * L'estimation, en valeurs pour 100 g. Une liste vide est valide : le prompt demande
 * d'omettre l'inconnu. Le libellé est recopié tel quel pour se rattacher à sa ligne.
 */
internal fun parseEstimation(raw: String, usage: TokenUsage? = null): EstimationOutcome {
    val foods = balancedBlocks(raw)
        .mapNotNull { block -> runCatching { Tolerant.parseToJsonElement(block) }.getOrNull() }
        .mapNotNull { it.firstArray() }
        .firstOrNull()
        ?.mapNotNull { it.toEstimateOrNull() }
        ?: return EstimationOutcome.Failed(AiError.Unparseable)

    return EstimationOutcome.Estimated(foods, usage)
}

/** Une estimation, ou rien. Une valeur négative est inconnue, pas zéro. */
private fun JsonElement.toEstimateOrNull(): EstimatedFood? {
    val dto = runCatching { Tolerant.decodeFromJsonElement(EstimateDto.serializer(), this) }.getOrNull()
    val label = dto?.label?.trim()?.takeIf { it.isNotEmpty() } ?: return null

    return EstimatedFood(
        label = label,
        per100g = NutrientValues(
            kcal = dto.kcal.positiveOrNull(),
            protein = dto.protein.positiveOrNull(),
            carbs = dto.carbs.positiveOrNull(),
            sugars = dto.sugars.positiveOrNull(),
            fat = dto.fat.positiveOrNull(),
            fiber = dto.fiber.positiveOrNull(),
        ),
    )
}

private fun Double?.positiveOrNull(): Double? = this?.takeIf { it >= 0.0 }

@Serializable
private data class EstimateDto(
    val label: String? = null,
    val kcal: Double? = null,
    val protein: Double? = null,
    val carbs: Double? = null,
    val sugars: Double? = null,
    val fat: Double? = null,
    val fiber: Double? = null,
)

@Serializable
private data class ItemDto(
    val label: String? = null,
    val quantity: Double? = null,
    val unit: String? = null,
    val confidence: Float? = null,
    /** Le poids total que le modèle attribue à la ligne, quand il s'est prononcé. */
    val grams: Double? = null,
)

/**
 * Les blocs équilibrés du texte, paresseusement : on garde le premier qui se décode (une
 * accolade dans une phrase d'introduction détournerait « le premier bloc »).
 */
private fun balancedBlocks(text: String): Sequence<String> = sequence {
    var from = text.indexOfAny(OPENERS)
    while (from >= 0) {
        val end = balancedEnd(text, from)
        if (end < 0) {
            // Un bloc jamais referme : reponse tronquee, rien apres.
            from = -1
        } else {
            yield(text.substring(from, end + 1))
            from = text.indexOfAny(OPENERS, end + 1)
        }
    }
}

/** L'index du délimiteur fermant, ou `-1`. Ceux dans une chaîne ou échappés ne comptent pas. */
private fun balancedEnd(text: String, start: Int): Int {
    val opening = text[start]
    val closing = if (opening == '[') ']' else '}'
    var depth = 0
    var inString = false
    var escaped = false

    for (index in start until text.length) {
        val char = text[index]
        when {
            escaped -> escaped = false
            inString && char == '\\' -> escaped = true
            char == '"' -> inString = !inString
            inString -> Unit
            char == opening -> depth++
            char == closing -> if (--depth == 0) return index
        }
    }
    return -1
}

/** Le tableau de lignes, que la réponse en soit un ou qu'elle en contienne un. */
private fun JsonElement.firstArray(): JsonArray? = when (this) {
    is JsonArray -> this
    is JsonObject -> values.filterIsInstance<JsonArray>().firstOrNull()
    else -> null
}

/**
 * Une ligne sans libellé ou sans quantité positive est écartée, seule. Une unité inconnue
 * devient `PIECE` ; une confiance hors bornes est ramenée dans l'intervalle.
 */
private fun JsonElement.toItemOrNull(): RecognizedItem? {
    val dto = runCatching { Tolerant.decodeFromJsonElement(ItemDto.serializer(), this) }.getOrNull() ?: return null
    val label = dto.label?.trim().orEmpty()
    val quantity = dto.quantity ?: 0.0

    return if (label.isEmpty() || quantity <= 0.0) {
        null
    } else {
        RecognizedItem(
            label = label,
            quantity = quantity,
            unit = estimatedUnit(dto.unit),
            confidence = (dto.confidence ?: 0f).coerceIn(0f, 1f),
            // Zero ou negatif : pas de poids.
            grams = dto.grams?.takeIf { it > 0.0 },
        )
    }
}

private fun estimatedUnit(raw: String?): EstimatedUnit =
    EstimatedUnit.entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: EstimatedUnit.PIECE

private val OPENERS = charArrayOf('[', '{')
