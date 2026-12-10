package app.hexavore.domain.opening

import app.hexavore.domain.ai.AiSettings
import app.hexavore.domain.report.CrashReports
import app.hexavore.domain.tour.TourSettings
import app.hexavore.domain.usecase.ObserveProgress
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * Ce que l'ouverture doit savoir pour choisir son message.
 *
 * @property aiConfigured une clé sert (décide des astuces sur la photo et la clé gratuite).
 * @property tourSeen le tour guidé a eu lieu ; avant lui, rien.
 * @property crashPending un rapport de plantage attend : il passe en premier, seul.
 * @property frozen les jours gelés par un joker dans la série en cours.
 * @property stage l'étape de ce qui pousse, pour montrer les deux à la même.
 */
data class OpeningSituation(
    val aiConfigured: Boolean,
    val tourSeen: Boolean,
    val crashPending: Boolean,
    val frozen: Set<LocalDate> = emptySet(),
    val stage: Int = 0,
) {
    /** Rien d'autre ne parle à cette ouverture : un message peut paraître. */
    val quiet: Boolean get() = tourSeen && !crashPending
}

/** Où l'ouverture lit sa situation. */
fun interface OpeningContext {
    suspend fun current(): OpeningSituation
}

/**
 * La situation, relue à chaque ouverture comptée. Un port en échec vaut la réponse
 * prudente plutôt qu'une exception.
 */
class OpeningSituations(
    private val ai: AiSettings,
    private val tour: TourSettings,
    private val crashes: CrashReports,
    private val progress: ObserveProgress,
) : OpeningContext {
    override suspend fun current(): OpeningSituation {
        val now = runCatching { progress().first() }.getOrNull()
        return OpeningSituation(
            aiConfigured = runCatching { ai.current() != null }.getOrDefault(false),
            tourSeen = runCatching { tour.observeSeen().first() }.getOrDefault(false),
            crashPending = runCatching { crashes.pending() != null }.getOrDefault(false),
            frozen = now?.streaks?.frozen.orEmpty(),
            stage = now?.stage ?: 0,
        )
    }
}
