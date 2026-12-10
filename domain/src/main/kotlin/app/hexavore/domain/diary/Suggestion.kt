package app.hexavore.domain.diary

import app.hexavore.domain.food.Food
import app.hexavore.domain.resolution.MatchVerdict

/**
 * Ce qu'un modèle a proposé pour une ligne, et ce que la résolution en a fait. Deux
 * incertitudes distinctes, la [confidence] du modèle et le [verdict] du catalogue : les
 * moyenner cacherait celle qui doute.
 */
data class Suggestion(
    /** La certitude du modèle sur l'aliment et la quantité, dans `[0, 1]`. */
    val confidence: Float,
    val verdict: MatchVerdict,
    /** Jusqu'à trois autres fiches acceptables, seulement en zone de relecture. */
    val alternatives: List<Food>,
    /**
     * `true` quand les grammes viennent d'un forfait (« 1 bol ») : l'écran doit le
     * signaler.
     */
    val estimated: Boolean,
    /**
     * `true` quand les macros viennent du modèle et non d'une fiche. Ce n'est pas une
     * source de fiche : une estimation n'entre jamais au catalogue.
     */
    val estimatedMacros: Boolean = false,
) {
    /** `true` sous le seuil où le résolveur cesse de remplir seul. */
    val unsure: Boolean get() = confidence < SURE
}

private const val SURE = 0.75f
