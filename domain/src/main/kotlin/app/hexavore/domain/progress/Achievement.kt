package app.hexavore.domain.progress

/**
 * Ce qui vient d'être atteint et se fête : un niveau. Un palier ne se fête pas en tombant ;
 * il attend qu'on le récupère, et c'est le niveau qu'il fait passer qui se fête.
 */
sealed interface Achievement {
    /**
     * Un niveau gagné ; le dernier, si plusieurs tombent d'un coup. [newStage] est l'étape
     * de ce qui pousse quand elle change avec lui, sinon `null`.
     */
    data class LevelReached(val level: Int, val newStage: Int?) : Achievement {
        companion object {
            /** Le niveau passé entre ces deux relevés de points, ou `null`. */
            fun between(before: Long, after: Long): LevelReached? {
                val from = Level.of(before)
                val to = Level.of(after)
                if (to.number <= from.number) return null
                val stage = Growth.stageOf(to)
                return LevelReached(to.number, stage.takeIf { it > Growth.stageOf(from) })
            }
        }
    }
}
