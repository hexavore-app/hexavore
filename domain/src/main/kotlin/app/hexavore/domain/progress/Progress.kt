package app.hexavore.domain.progress

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Toute la progression en un objet : l'accueil et l'écran dédié parlent du même instant. */
data class Progress(
    val points: Long,
    val level: Level,
    val streaks: Streaks,
    val tally: Tally,
    /** Les paliers débloqués, avec le jour où ils l'ont été. */
    val unlocked: Map<Badge, LocalDate>,
    /**
     * Le prochain palier à tomber, `null` quand tout est pris. Calculé ici pour que deux
     * écrans désignent le même.
     */
    val next: Badge?,
    /** Ce qui pousse fane-t-il, ou se remet-il ? */
    val vitality: Vitality = Vitality.FLOURISHING,
) {
    /** L'étape de ce qui pousse, tirée du niveau. */
    val stage: Int get() = Growth.stageOf(level)

    /** Ce palier est-il pris ? */
    operator fun contains(badge: Badge): Boolean = badge in unlocked

    companion object {
        val NONE = Progress(
            points = 0,
            level = Level.of(0),
            streaks = Streaks.NONE,
            tally = Tally(),
            unlocked = emptyMap(),
            next = Badge.STREAK_3,
        )
    }
}

/**
 * Ce que la progression garde et que le journal ne peut redire : trois planchers et des
 * dates de déblocage. La lecture prend le plus grand de ce que donne le journal et de ce
 * qui est rangé.
 */
interface ProgressStore {
    fun observe(): Flow<StoredProgress>

    /**
     * Relève les planchers, et n'écrit que s'ils montent (sinon l'écran qui l'observe et le
     * déclenche bouclerait).
     */
    suspend fun raise(points: Long, bestStreak: Int, bestPerfectStreak: Int)

    /** Range un palier avec sa date. Un palier déjà pris ne change pas de date. */
    suspend fun unlock(badge: Badge, on: LocalDate)
}

/** Ce que le stockage rend. */
data class StoredProgress(
    val points: Long = 0,
    val bestStreak: Int = 0,
    val bestPerfectStreak: Int = 0,
    val unlocked: Map<Badge, LocalDate> = emptyMap(),
)
