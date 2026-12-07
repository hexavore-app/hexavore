package app.hexavore.domain.ai

import app.hexavore.domain.food.Food

/** Ce qu'une analyse a rendu, et ce qu'elle a coûté quand le fournisseur le dit. */
data class Recognition(val items: List<RecognizedItem>, val usage: TokenUsage? = null)

/**
 * Une ligne telle que le modèle l'a vue : un libellé libre et une quantité estimée. Le
 * résolveur en fera une fiche et des macros.
 */
data class RecognizedItem(
    /** « jus d'orange ». En français, au singulier, sans marque — le prompt l'exige. */
    val label: String,
    /** Toujours strictement positive : une ligne qui n'en a pas est écartée au parsing. */
    val quantity: Double,
    val unit: EstimatedUnit,
    /**
     * La certitude du modèle sur l'aliment **et** la quantité, dans `[0, 1]`, affichée
     * ligne par ligne.
     */
    val confidence: Float,
    /**
     * Le poids de la ligne entière selon le modèle, `null` s'il s'est tu. Rattrape « 5
     * cacahuètes », que le forfait d'une pièce surestimait cent fois.
     */
    val grams: Double? = null,
    /**
     * La fiche que le modèle a choisie lui-même sur le chemin outillé, parmi les candidats
     * montrés. `null` sinon : la ligne part en résolution ou en estimation.
     */
    val chosen: Food? = null,
)

/**
 * L'unité d'une quantité estimée. Pas
 * [QuantityUnit][app.hexavore.domain.diary.QuantityUnit] : « un bol » ne pèse rien tant que
 * la conversion n'a pas tranché.
 */
enum class EstimatedUnit {
    G,
    ML,
    PIECE,
    SLICE,
    TBSP,
    TSP,
    BOWL,
    PLATE,
    GLASS,
}

/**
 * Les jetons consommés, quand l'API les renvoie. Mieux vaut rien qu'un zéro qui passerait
 * pour gratuit.
 */
data class TokenUsage(val input: Int, val output: Int)
