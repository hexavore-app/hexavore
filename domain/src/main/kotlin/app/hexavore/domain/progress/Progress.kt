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
     * Les paliers débloqués dont les points attendent d'être récupérés, sans limite de
     * temps. Leurs points ne comptent pas encore.
     */
    val claimable: Set<Badge> = emptySet(),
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

    /** Le prochain palier de cette famille, dans l'ordre des seuils ; `null` quand tout est pris. */
    fun nextIn(family: Badge.Family): Badge? = Badge.entries.firstOrNull { it.family == family && it !in unlocked }

    /**
     * Où l'on en est vers ce palier, borné à son seuil. Pour une série, la série **en
     * cours** : c'est elle qui doit atteindre le seuil, pas la meilleure.
     */
    fun towards(badge: Badge): Int = when (badge.family) {
        Badge.Family.STREAK -> streaks.logging
        Badge.Family.VOLUME -> tally.dishes
        Badge.Family.PERFECT -> streaks.perfect
        Badge.Family.DISCOVERY -> if (badge in tally.discovered) 1 else 0
    }.coerceAtMost(badge.threshold)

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

    /**
     * Range un palier avec sa date, ses points à récupérer. Un palier déjà pris ne change
     * ni de date ni d'état.
     */
    suspend fun unlock(badge: Badge, on: LocalDate)

    /** Les points du palier sont récupérés. Sans effet sur un palier absent ou déjà récupéré. */
    suspend fun claim(badge: Badge)
}

/**
 * Ce que le stockage rend. [unclaimed] plutôt que l'inverse : un palier rangé avant qu'on
 * récupère (une mise à jour, une vieille sauvegarde) compte comme récupéré.
 */
data class StoredProgress(
    val points: Long = 0,
    val bestStreak: Int = 0,
    val bestPerfectStreak: Int = 0,
    val unlocked: Map<Badge, LocalDate> = emptyMap(),
    val unclaimed: Set<Badge> = emptySet(),
)
