package app.hexavore.integration.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * La forme de la réponse, une fois pour tous les fournisseurs. `confidence` n'est pas
 * bornée : les contraintes numériques ne sont pas acceptées, le parseur ramène la valeur.
 *
 * @param strict ajoute `additionalProperties: false`, exigé par Anthropic et refusé par
 *   Gemini.
 */
internal fun recognitionSchema(strict: Boolean): JsonObject = Json.parseToJsonElement(
    """
    {
      "type": "object",
      "properties": {
        "items": {
          "type": "array",
          "items": {
            "type": "object",
            "properties": {
              "label": { "type": "string" },
              "quantity": { "type": "number" },
              "unit": {
                "type": "string",
                "enum": ["G", "ML", "PIECE", "SLICE", "TBSP", "TSP", "BOWL", "PLATE", "GLASS"]
              },
              "confidence": { "type": "number" },
              "grams": ${unknowable(strict)}
            },
            "required": ["label", "quantity", "unit", "confidence", "grams"]${closure(strict)}
          }
        }
      },
      "required": ["items"]${closure(strict)}
    }
    """.trimIndent(),
) as JsonObject

/**
 * La forme d'une estimation groupée. Les six valeurs sont requises et peuvent valoir
 * `null` : le décodage contraint de Gemini tait par défaut ce qui n'est pas dans
 * `required`.
 */
internal fun estimationSchema(strict: Boolean): JsonObject = Json.parseToJsonElement(
    """
    {
      "type": "object",
      "properties": {
        "foods": {
          "type": "array",
          "items": {
            "type": "object",
            "properties": {
              "label": { "type": "string" },
              "kcal": ${unknowable(strict)},
              "protein": ${unknowable(strict)},
              "carbs": ${unknowable(strict)},
              "sugars": ${unknowable(strict)},
              "fat": ${unknowable(strict)},
              "fiber": ${unknowable(strict)}
            },
            "required": ["label", "kcal", "protein", "carbs", "sugars", "fat", "fiber"]${closure(strict)}
          }
        }
      },
      "required": ["foods"]${closure(strict)}
    }
    """.trimIndent(),
) as JsonObject

/**
 * Un nombre qui peut être inconnu : union de types pour Anthropic, `nullable` pour Gemini
 * (OpenAPI 3.0).
 */
internal fun unknowable(strict: Boolean) =
    if (strict) """{ "type": ["number", "null"] }""" else """{ "type": "number", "nullable": true }"""

/** `additionalProperties: false`, ou rien ; partagé avec `Tooling.kt`. */
internal fun closure(strict: Boolean) = if (strict) ",\n\"additionalProperties\": false" else ""
