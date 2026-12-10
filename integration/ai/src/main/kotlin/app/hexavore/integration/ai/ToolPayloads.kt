package app.hexavore.integration.ai

import app.hexavore.domain.ai.FoodCandidate
import app.hexavore.domain.ai.LabelCandidates
import app.hexavore.domain.ai.Recognition
import app.hexavore.domain.ai.RecognitionOutcome
import app.hexavore.domain.ai.TokenUsage
import app.hexavore.domain.food.Food
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/**
 * La réponse de l'outil de recherche, en JSON compact sans champs vides. Les teneurs
 * gardent leur `null` : inconnu n'est pas zéro.
 */
internal fun List<LabelCandidates>.asToolAnswer(): String {
    // Hors du `buildString`, ou `forEachIndexed` s'appliquerait aux caracteres.
    val groups = this
    return buildString {
        append("""{"resultats":[""")
        groups.forEachIndexed { index, group ->
            if (index > 0) append(',')
            append("""{"libelle":${group.label.quoted()},"candidats":[""")
            group.candidates.forEachIndexed { position, candidate ->
                if (position > 0) append(',')
                append(candidate.asJson())
            }
            append("]}")
        }
        append("]}")
    }
}

private fun FoodCandidate.asJson(): String = buildString {
    append("""{"reference":${reference.quoted()},"nom":${name.quoted()}""")
    group?.let { append(""","rayon":${it.quoted()}""") }
    append(""","pour_100g":{""")
    append(""""kcal":${per100g.kcal.orNull()},"proteines":${per100g.protein.orNull()}""")
    append(""","glucides":${per100g.carbs.orNull()},"sucres":${per100g.sugars.orNull()}""")
    append(""","lipides":${per100g.fat.orNull()},"fibres":${per100g.fiber.orNull()}""")
    append("}}")
}

private fun Double?.orNull(): String = this?.toString() ?: "null"

/** Une chaîne échappée : la réponse est un assemblage, pas un type. */
private fun String.quoted(): String = JsonPrimitive(this).toString()

/**
 * Le coût de la conversation entière : chaque tour renvoie tout. Un tour sans jetons rend
 * le total inconnu.
 */
internal fun List<TokenUsage?>.total(): TokenUsage? {
    val connus = filterNotNull()
    if (connus.isEmpty() || connus.size != size) return null
    return TokenUsage(input = connus.sumOf { it.input }, output = connus.sumOf { it.output })
}

/** Les libellés demandés ; un argument malformé donne une liste vide. */
internal fun JsonObject.requestedLabels(): List<String> =
    runCatching { this["libelles"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty() }.getOrDefault(emptyList())

/**
 * Le repas rendu, relié aux fiches montrées. Une référence inventée repart vers
 * l'estimation.
 */
internal fun parseSubmitted(arguments: JsonObject, shown: Map<String, Food>, usage: TokenUsage?): RecognitionOutcome {
    val outcome = parseRecognition(arguments.toString(), usage)
    if (outcome !is RecognitionOutcome.Recognized) return outcome

    val references = arguments.referencesByLabel()
    return RecognitionOutcome.Recognized(
        Recognition(
            items = outcome.recognition.items.map { item ->
                item.copy(chosen = references[item.label]?.let { shown[it] })
            },
            usage = outcome.recognition.usage,
        ),
    )
}

/**
 * Les références choisies, par libellé (le parseur écarte des lignes, les positions ne
 * tiennent pas).
 */
private fun JsonObject.referencesByLabel(): Map<String, String> = runCatching {
    this["items"]
        ?.jsonArray
        ?.mapNotNull { element ->
            val line = element as? JsonObject ?: return@mapNotNull null
            val label = line["label"]?.jsonPrimitive?.contentOrNullSafely() ?: return@mapNotNull null
            val reference = line["reference"]?.jsonPrimitive?.contentOrNullSafely() ?: return@mapNotNull null
            label to reference
        }
        ?.toMap()
        .orEmpty()
}.getOrDefault(emptyMap())

/** Le contenu, ou `null` si le champ porte le littéral JSON `null`. */
private fun JsonPrimitive.contentOrNullSafely(): String? =
    content.takeIf { isString || it != "null" }?.takeIf { it.isNotBlank() && it != "null" }
