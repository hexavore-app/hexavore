package app.hexavore.integration.ai

import app.hexavore.domain.ai.AiConfiguration
import app.hexavore.domain.ai.AiError
import app.hexavore.domain.ai.CatalogueTool
import app.hexavore.domain.ai.RecognitionInput
import app.hexavore.domain.ai.RecognitionOutcome
import app.hexavore.domain.ai.TOOL_ROUNDS
import app.hexavore.domain.ai.TokenUsage
import app.hexavore.domain.food.Food
import kotlinx.serialization.json.JsonObject
import retrofit2.Response

/**
 * La boucle d'outillage côté Anthropic. Le modèle appelle [TOOL_SEARCH], puis [TOOL_SUBMIT]
 * avec son repas. Une réponse en texte ou des tours épuisés sont un échec : l'appelant
 * retombe sur l'analyse ordinaire. `shown` garde les fiches montrées (une référence
 * inventée part à l'estimation) ; `rounds` cumule le coût de chaque tour (le fournisseur ne
 * garde aucun état).
 */
internal suspend fun AnthropicApi.deepRecognize(
    input: RecognitionInput,
    configuration: AiConfiguration,
    prompt: SystemPrompt,
    catalogue: CatalogueTool,
): RecognitionOutcome {
    val messages = mutableListOf(AnthropicMessage(role = "user", content = input.blocks().map { it.asJson() }))
    val shown = mutableMapOf<String, Food>()
    val rounds = mutableListOf<TokenUsage?>()

    // Un tour de plus que les recherches, pour conclure.
    repeat(TOOL_ROUNDS + 1) {
        val response = messages(
            configuration.endpoint(),
            configuration.apiKey.value,
            configuration.toolRequest(messages, prompt),
        )
        // Chaque tour se paie : ce qu'on comptera est la conversation entiere.
        rounds += response.body()?.usage?.toDomain()
        when (val turn = response.asTurn(shown, rounds.total())) {
            is Turn.Done -> return turn.outcome
            is Turn.Searching -> {
                val groups = catalogue.candidatesFor(turn.labels)
                groups.forEach { group -> group.candidates.forEach { shown[it.reference] = it.food } }

                // Tel quel : ses blocs de raisonnement portent une signature.
                messages += AnthropicMessage(role = "assistant", content = turn.content)
                messages += AnthropicMessage(
                    role = "user",
                    content = listOf(
                        ToolResultBlock(toolUseId = turn.callId, content = groups.asToolAnswer()).asJson(),
                    ),
                )
            }
        }
    }
    // Trois recherches sans conclure : on arrete.
    return RecognitionOutcome.Failed(AiError.NothingRecognized)
}

/** Ce qu'un tour a produit : une recherche à satisfaire, ou une issue. */
private sealed interface Turn {
    data class Searching(val labels: List<String>, val callId: String, val content: List<JsonObject>) : Turn

    data class Done(val outcome: RecognitionOutcome) : Turn
}

private fun Response<AnthropicResponse>.asTurn(shown: Map<String, Food>, billed: TokenUsage?): Turn =
    body()?.asTurn(shown, billed) ?: Turn.Done(RecognitionOutcome.Failed(toolFailure()))

/** Ce que ce tour a donne. */
private fun AnthropicResponse.asTurn(shown: Map<String, Food>, billed: TokenUsage?): Turn {
    val call = content.mapNotNull { it.asResponseBlock() }.firstOrNull { it.type == TOOL_USE_BLOCK }
    val arguments = call?.input
    return when {
        // Il a repondu en texte au lieu d'appeler l'outil de reponse : on ne devine pas.
        call == null -> Turn.Done(RecognitionOutcome.Failed(AiError.NothingRecognized))
        arguments == null -> Turn.Done(RecognitionOutcome.Failed(AiError.Unparseable))
        call.name == TOOL_SUBMIT -> Turn.Done(parseSubmitted(arguments, shown, billed))
        else -> Turn.Searching(arguments.requestedLabels(), call.id.orEmpty(), content)
    }
}

/** La requête d'un tour : les deux outils, sans `output_config`. */
private fun AiConfiguration.toolRequest(messages: List<AnthropicMessage>, prompt: SystemPrompt) = AnthropicRequest(
    model = model,
    maxTokens = TOOL_MAX_TOKENS,
    system = prompt.text(),
    messages = messages,
    tools = listOf(
        AnthropicTool(TOOL_SEARCH, SEARCH_DESCRIPTION, searchToolSchema(strict = true)),
        AnthropicTool(TOOL_SUBMIT, SUBMIT_DESCRIPTION, submitToolSchema(strict = true)),
    ),
    toolChoice = ToolChoice(),
)

/** L'échec d'un tour : corps nul illisible, sinon le code. */
private fun Response<AnthropicResponse>.toolFailure(): AiError = if (isSuccessful) AiError.Unparseable else toAiError()

private const val TOOL_USE_BLOCK = "tool_use"

/** Plus large que le chemin ordinaire : une boucle accumule dans le même plafond. */
private const val TOOL_MAX_TOKENS = 8192

private const val SEARCH_DESCRIPTION =
    "Cherche des aliments dans le catalogue nutritionnel de l'application. " +
        "Appelle-le avec tous les aliments que tu as identifiés, en une fois. " +
        "Pour chaque libellé, tu recevras jusqu'à six fiches avec leur nom complet, " +
        "leur rayon et leurs valeurs pour 100 g."

private const val SUBMIT_DESCRIPTION =
    "Rends le repas analysé. Pour chaque aliment, donne « reference » si l'une des " +
        "fiches proposées correspond vraiment — c'est ce qui donne des valeurs mesurées " +
        "plutôt qu'estimées. Omets « reference » si aucune ne convient : l'application " +
        "estimera elle-même les valeurs, ce qui vaut mieux qu'une fiche approchante."
