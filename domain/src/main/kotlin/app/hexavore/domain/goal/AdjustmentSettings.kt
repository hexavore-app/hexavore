package app.hexavore.domain.goal

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Ce que l'utilisateur a répondu aux suggestions : l'adaptation est-elle voulue, quand
 * a-t-il accepté, quand a-t-il écarté. Un refus n'écrit rien ailleurs.
 */
interface AdjustmentSettings {
    fun observe(): Flow<AdjustmentSetup>

    /** Un ajustement vient d'être accepté. */
    suspend fun accepted(on: LocalDate)

    /** Une suggestion vient d'être écartée. Elle reviendra dans deux semaines. */
    suspend fun ignored(on: LocalDate)

    /** « Ne plus proposer ». Définitif jusqu'à ce que l'utilisateur revienne dessus. */
    suspend fun stop()

    /**
     * Repose l'état entier porté par une sauvegarde, pour qu'un « ne plus proposer »
     * survive à la restauration.
     */
    suspend fun restore(setup: AdjustmentSetup)
}

/** L'état de l'adaptation hebdomadaire. [enabled] est vrai par défaut. */
data class AdjustmentSetup(
    val enabled: Boolean = true,
    val lastAcceptedOn: LocalDate? = null,
    val lastIgnoredOn: LocalDate? = null,
) {
    /**
     * `true` quand une suggestion peut paraître ce jour-là. Accepter comme ignorer imposent
     * un silence : il faut deux semaines pour mesurer une correction, et reproposer le
     * lendemain serait insister.
     */
    fun openOn(day: LocalDate): Boolean = enabled && quietSince(lastAcceptedOn, day) && quietSince(lastIgnoredOn, day)

    private fun quietSince(response: LocalDate?, day: LocalDate): Boolean =
        response == null || ChronoUnit.DAYS.between(response, day) >= QUIET_DAYS_AFTER_RESPONSE
}
