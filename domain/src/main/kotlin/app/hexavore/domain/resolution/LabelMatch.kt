package app.hexavore.domain.resolution

import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodRanking

/**
 * Ce qu'un libellé du modèle est devenu, candidats pesés. Plat, car `MatchVerdict` porte
 * déjà les trois issues.
 */
data class LabelMatch(
    val verdict: MatchVerdict,
    /**
     * Le candidat retenu, `null` exactement quand [verdict] vaut [MatchVerdict.NONE] (sous
     * 0,40 : repli IA).
     */
    val food: Food?,
    /** La confiance du meilleur candidat, même écarté ; zéro sans aucun candidat. */
    val confidence: Double,
    /** Les alternatives, en zone de relecture seulement. */
    val alternatives: List<Food>,
)

/**
 * Le meilleur candidat, son verdict, et ses alternatives.
 *
 * Le classement est refait sur la confiance : le contrat de la recherche ne promet pas cet
 * ordre. Le tri est stable, donc l'ordre reçu départage les ex æquo. Les alternatives
 * passent par le même seuil que la décision, pour que 0,40 n'existe qu'à un endroit.
 *
 * @param normalisedQuery la requête qui a trouvé [candidates], pas le libellé d'origine.
 */
fun matchFor(candidates: List<Food>, normalisedQuery: String): LabelMatch {
    val ranked = candidates.sortedByDescending { FoodRanking.confidence(it, normalisedQuery) }
    val best = ranked.firstOrNull() ?: return NOTHING_FOUND

    val confidence = FoodRanking.confidence(best, normalisedQuery)
    val verdict = verdictFor(confidence)
    return LabelMatch(
        verdict = verdict,
        food = best.takeIf { verdict != MatchVerdict.NONE },
        confidence = confidence,
        alternatives = if (verdict == MatchVerdict.REVIEW) ranked.alternativesTo(normalisedQuery) else emptyList(),
    )
}

/** Les suivants du classement que l'on accepterait aussi, dans la limite de trois. */
private fun List<Food>.alternativesTo(normalisedQuery: String): List<Food> = drop(1)
    .filter { verdictFor(FoodRanking.confidence(it, normalisedQuery)) != MatchVerdict.NONE }
    .take(MAX_ALTERNATIVES)

/** Une recherche sans résultat, dont la confiance est nulle faute de quoi que ce soit à peser. */
private val NOTHING_FOUND = LabelMatch(MatchVerdict.NONE, food = null, confidence = 0.0, alternatives = emptyList())

/** « jusqu'à 3 alternatives », dit docs/aliments.md. */
private const val MAX_ALTERNATIVES = 3
