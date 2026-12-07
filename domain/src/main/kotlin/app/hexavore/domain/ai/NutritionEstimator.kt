package app.hexavore.domain.ai

import app.hexavore.domain.nutrition.NutrientValues

/**
 * Le dernier recours : demander au modèle les valeurs des aliments qu'aucune base ne
 * connaît (« tofu fumé au sésame »), pour qu'une ligne ait au moins une énergie.
 *
 * C'est l'exception à « le modèle identifie, les bases calculent », tenue par trois
 * garde-fous : un seul appel groupé, rien n'entre au catalogue, et la ligne est marquée
 * estimée. Port distinct de [FoodRecognizer] : autre question, autre prompt, autre
 * confiance.
 */
fun interface NutritionEstimator {
    /** Les valeurs pour 100 g de chaque libellé. Une liste vide ne part pas sur le réseau. */
    suspend fun estimate(labels: List<String>): EstimationOutcome
}

/** Ce qu'une estimation groupée peut répondre. Deux cas, comme la reconnaissance. */
sealed interface EstimationOutcome {
    /**
     * Ce que le modèle a su estimer, pas forcément tous les libellés. [usage] sert au
     * compteur de coût.
     */
    data class Estimated(val foods: List<EstimatedFood>, val usage: TokenUsage? = null) : EstimationOutcome

    data class Failed(val error: AiError) : EstimationOutcome
}

/**
 * Un libellé, **à l'identique de la demande**, et ses valeurs pour 100 g. Un libellé
 * reformulé ne se rattache plus et est écarté.
 */
data class EstimatedFood(val label: String, val per100g: NutrientValues)
