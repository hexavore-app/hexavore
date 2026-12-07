package app.hexavore.core.testing

import app.hexavore.domain.diary.SelectedDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

/**
 * Le jour regarde en memoire, comme en production. [today] est obligatoire, pour que le
 * faux range `null` pour aujourd'hui comme le vrai. Eprouve avec lui par
 * `SelectedDayContract`.
 */
class InMemorySelectedDay(private val today: LocalDate, initial: LocalDate? = null) : SelectedDay {
    private val day = MutableStateFlow(initial)

    override fun observe(): Flow<LocalDate?> = day

    override fun current(): LocalDate? = day.value

    /** Aujourd'hui se range comme `null`, comme dans l'implementation reelle. */
    override fun select(date: LocalDate?) {
        day.value = date?.takeIf { it != today }
    }
}
