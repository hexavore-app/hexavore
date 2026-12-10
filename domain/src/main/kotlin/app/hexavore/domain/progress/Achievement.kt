package app.hexavore.domain.progress

/** Ce qui vient d'être atteint et se fête : un palier, ou un niveau. */
sealed interface Achievement {
    data class BadgeUnlocked(val badge: Badge) : Achievement

    /**
     * Un niveau gagné ; le dernier, si plusieurs tombent d'un coup. [newStage] est l'étape
     * de ce qui pousse quand elle change avec lui, sinon `null`.
     */
    data class LevelReached(val level: Int, val newStage: Int?) : Achievement
}
