package app.hexavore.domain.ai

import app.hexavore.domain.food.Food
import app.hexavore.domain.nutrition.NutrientValues

/**
 * Le catalogue, tel qu'un modèle peut l'interroger : c'est le modèle qui choisit la fiche,
 * pas un score de ressemblance (« abricot » devenait « jus d'abricot »).
 *
 * Chaque candidat porte son nom, son rayon et ses macros pour 100 g, qui départagent un
 * fruit de son jus. Pas de portions : l'unité est tranchée par la conversion.
 */
fun interface CatalogueTool {
    /**
     * Les candidats pour chaque libellé, dans l'ordre des libellés et étiquetés. Une liste
     * vide autorise le modèle à estimer.
     */
    suspend fun candidatesFor(labels: List<String>): List<LabelCandidates>
}

/** Ce que le catalogue propose pour un libellé. */
data class LabelCandidates(val label: String, val candidates: List<FoodCandidate>)

/**
 * Une fiche proposée au modèle. Seule [reference] (code CIQUAL ou code-barres) voyage ;
 * [food] reste ici, donc pas de relecture. Une référence inventée ne correspond à rien et
 * la ligne part en estimation.
 */
data class FoodCandidate(val reference: String, val food: Food) {
    val name: String get() = food.name

    /** Le rayon, quand la fiche en a un : « Fruits », « Viandes ». Il désambiguïse à lui seul, souvent. */
    val group: String? get() = food.category?.name

    val per100g: NutrientValues get() = food.per100g
}

/**
 * Six candidats et non vingt : chacun coûte des jetons, et la bonne réponse n'est jamais
 * septième.
 */
const val TOOL_CANDIDATES = 6

/**
 * Trois allers-retours : un seul ne permet pas de se rattraper, au-delà l'analyse dépasse
 * la minute.
 */
const val TOOL_ROUNDS = 3
