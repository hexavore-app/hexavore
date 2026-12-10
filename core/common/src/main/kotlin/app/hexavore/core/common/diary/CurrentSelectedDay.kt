package app.hexavore.core.common.diary

import app.hexavore.domain.diary.SelectedDay
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Le jour regardé, en mémoire. Rouvrir l'application montre aujourd'hui : un jour retrouvé
 * des semaines plus tard ferait noter au mauvais endroit.
 */
@Singleton
class CurrentSelectedDay @Inject constructor(private val clock: Clock) : SelectedDay {
    private val day = MutableStateFlow<LocalDate?>(null)

    override fun observe(): Flow<LocalDate?> = day

    override fun current(): LocalDate? = day.value

    /**
     * Aujourd'hui se range comme `null`, pour qu'un ecran ouvert la nuit passe au
     * lendemain.
     */
    override fun select(date: LocalDate?) {
        day.value = date?.takeIf { it != clock.today() }
    }
}
