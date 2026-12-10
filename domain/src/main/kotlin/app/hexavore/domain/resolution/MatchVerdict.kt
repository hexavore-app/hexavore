package app.hexavore.domain.resolution

/**
 * Ce que le résolveur fait d'un candidat : remplir seul, remplir en signalant avec des
 * alternatives, ou ne rien remplir.
 */
enum class MatchVerdict {
    /** Confiance ≥ 0,75. La ligne se remplit seule. */
    AUTOMATIC,

    /**
     * Entre 0,40 et 0,75 : le meilleur candidat est retenu et la ligne signalée, avec ses
     * alternatives.
     */
    REVIEW,

    /** En dessous de 0,40. Aucune correspondance ; c'est le repli IA qui prend. */
    NONE,
}

/**
 * Le verdict d'une confiance. Seuils non calibrés : `FoodRanking.confidence` règle
 * l'échelle pour qu'un nom exact passe et qu'un préfixe seul ne passe pas.
 */
fun verdictFor(confidence: Double): MatchVerdict = when {
    confidence >= AUTOMATIC_THRESHOLD -> MatchVerdict.AUTOMATIC
    confidence >= REVIEW_THRESHOLD -> MatchVerdict.REVIEW
    else -> MatchVerdict.NONE
}

private const val AUTOMATIC_THRESHOLD = 0.75
private const val REVIEW_THRESHOLD = 0.40
