package app.hexavore.domain.goal

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Les objectifs, et leur histoire. Pas de mise à jour : [replace] est le seul chemin
 * d'écriture, et il clôt l'ancien en ouvrant le nouveau.
 */
interface Goals {
    /** L'objectif qui vaut pour cette journée. `null` avant le premier objectif. */
    fun observeGoalOn(date: LocalDate): Flow<Goal?>

    /** L'objectif courant, celui dont la date de fin est nulle. */
    fun observeCurrent(): Flow<Goal?>

    /** Toutes les versions, la plus recente d'abord, pour lire une plage de jours d'un coup. */
    fun observeAll(): Flow<List<Goal>>

    /**
     * Clôt l'objectif courant au début du nouveau et écrit celui-ci, en une seule
     * opération.
     */
    suspend fun replace(goal: Goal)
}

/** L'objectif qui valait ce jour-la, selon [Goal.coversOn]. `null` avant le premier. */
fun List<Goal>.activeOn(date: LocalDate): Goal? = firstOrNull { it.coversOn(date) }
