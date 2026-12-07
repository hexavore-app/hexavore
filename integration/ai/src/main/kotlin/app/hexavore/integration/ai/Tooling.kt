package app.hexavore.integration.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Les deux outils, communs aux fournisseurs. La réponse finale passe par [TOOL_SUBMIT] :
 * rien ne dit qu'un schéma forcé se combine avec un appel d'outil. Un seul appel par tour.
 */
internal const val TOOL_SEARCH = "chercher_aliments"

internal const val TOOL_SUBMIT = "rendre_le_repas"

/**
 * L'outil de recherche. Sa description dit quand l'appeler et ce qu'il rend : le modèle
 * décide sur elle.
 */
internal fun searchToolSchema(strict: Boolean): JsonObject = Json.parseToJsonElement(
    """
    {
      "type": "object",
      "properties": {
        "libelles": {
          "type": "array",
          "items": { "type": "string" },
          "description": "Les noms d'aliments à chercher, en français, au singulier."
        }
      },
      "required": ["libelles"]${closure(strict)}
    }
    """.trimIndent(),
) as JsonObject

/**
 * L'outil de réponse. `reference` est facultative : l'omettre envoie la ligne à
 * l'estimation, sans référence inventée.
 */
internal fun submitToolSchema(strict: Boolean): JsonObject = Json.parseToJsonElement(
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
              "grams": ${unknowable(strict)},
              "reference": ${optionalString(strict)}
            },
            "required": ["label", "quantity", "unit", "confidence", "grams"]${closure(strict)}
          }
        }
      },
      "required": ["items"]${closure(strict)}
    }
    """.trimIndent(),
) as JsonObject

/** Une référence, ou rien, dans les deux dialectes. */
private fun optionalString(strict: Boolean) =
    if (strict) """{ "type": ["string", "null"] }""" else """{ "type": "string", "nullable": true }"""
