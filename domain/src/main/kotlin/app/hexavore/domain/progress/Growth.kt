package app.hexavore.domain.progress

/**
 * Ce qui pousse avec la progression : une plante ou un cristal, au choix dans l'apparence.
 * Changer ne coûte rien : l'autre reprend à la même étape.
 */
enum class GrowthKind {
    /** L'arbre-cabane. Le défaut. */
    PLANT,

    /** La flèche de cristal. */
    CRYSTAL,
}

/**
 * Les étapes, tirées du niveau. Le niveau ne redescend pas, l'étape non plus : ne plus noter
 * fait faner ([Vitality]), jamais reculer.
 */
object Growth {
    /** Le niveau où commence chaque étape. Les premières vont vite, la dernière prend un an. */
    val STAGE_LEVELS: List<Int> = listOf(1, 2, 4, 6, 9, 13, 18, 25)

    /** L'étape de ce niveau, de 0 à `STAGE_LEVELS.lastIndex`. */
    fun stageOf(level: Level): Int = STAGE_LEVELS.indexOfLast { level.number >= it }.coerceAtLeast(0)

    /** Le niveau de l'étape suivante, `null` à la dernière. */
    fun nextStageLevel(stage: Int): Int? = STAGE_LEVELS.getOrNull(stage + 1)
}

/**
 * L'état de ce qui pousse, tiré de la série de saisie. Seul le fait de noter compte : ni le
 * nombre de calories ni la journée parfaite.
 */
enum class Vitality {
    /** La série tient, ou n'a jamais cassé. */
    FLOURISHING,

    /** La série a cassé : des jours vides que les jokers n'ont pas couverts. */
    WILTED,

    /** On a repris après une cassure : les [RECOVERY_DAYS] premiers jours. */
    RECOVERING,
    ;

    companion object {
        /** Combien de jours dure la reprise. */
        const val RECOVERY_DAYS: Int = 3

        /** L'état que donne cette série. */
        fun of(run: LoggingRun): Vitality = when {
            !run.broken -> FLOURISHING
            run.days == 0 -> WILTED
            run.days <= RECOVERY_DAYS -> RECOVERING
            else -> FLOURISHING
        }
    }
}
