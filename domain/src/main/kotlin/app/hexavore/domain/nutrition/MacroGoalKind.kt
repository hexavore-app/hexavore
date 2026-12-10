package app.hexavore.domain.nutrition

/**
 * L'atteindre, ou ne pas le dépasser. Une règle nutritionnelle, donc dans le domaine :
 * sinon une jauge de sucres finirait par se remplir comme une récompense.
 */
enum class MacroGoalKind {
    /** À atteindre : calories, protéines, fibres. Leur jauge se remplit. */
    TARGET,

    /**
     * À ne pas dépasser : glucides, sucres, lipides. Rester dessous est le cas normal ; la
     * jauge reste éteinte. Le plancher des lipides est garanti par le calcul de l'objectif.
     */
    LIMIT,
}
