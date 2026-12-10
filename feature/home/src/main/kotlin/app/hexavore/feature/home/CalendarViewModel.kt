package app.hexavore.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.time.Clock
import app.hexavore.domain.usecase.CalendarDay
import app.hexavore.domain.usecase.GetCalendar
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.WeekFields
import java.util.Locale
import javax.inject.Inject

/**
 * Ce que le calendrier montre : le mois visible et ses deux voisins, relus quand on
 * feuillette (`flatMapLatest` abandonne la lecture précédente). Un modèle pour la semaine
 * et le mois.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
internal class CalendarViewModel @Inject constructor(getCalendar: GetCalendar, private val clock: Clock) :
    ViewModel() {
    /** Le mois autour duquel on lit, poussé par le mois déplié. */
    private val anchor = MutableStateFlow(YearMonth.from(clock.today()))

    // Un `StateFlow` ne re-emet deja pas une valeur egale.
    val uiState: StateFlow<CalendarUiState> = anchor
        .flatMapLatest { shown -> getCalendar(shown.minusMonths(1).atDay(1), shown.plusMonths(1).atEndOfMonth()) }
        .map { days -> state(days.associateBy(CalendarDay::date)) }
        // Une lecture ratee dessine le calendrier sans anneau.
        .catch { emit(state(emptyMap())) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS),
            initialValue = state(emptyMap()),
        )

    /** Le mois visible a changé : on relit autour de lui. */
    fun onVisibleMonth(month: YearMonth) {
        anchor.value = month
    }

    private fun state(days: Map<LocalDate, CalendarDay>) = CalendarUiState(today = clock.today(), days = days)

    private companion object {
        const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
    }
}

/**
 * L'état du calendrier. [days] ne contient que les jours notés : un jour absent est sans
 * saisie, jamais à zéro.
 */
internal data class CalendarUiState(
    val today: LocalDate,
    val days: Map<LocalDate, CalendarDay> = emptyMap(),
    /**
     * Le premier jour de la semaine, passé en paramètre : lu dans l'environnement, il
     * n'était pas testable.
     */
    val firstDayOfWeek: DayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek,
) {
    /** La semaine calendaire en cours, et non sept jours glissants. */
    val week: List<LocalDate>
        get() {
            val back = ((today.dayOfWeek.value - firstDayOfWeek.value) + DAYS_PER_WEEK) % DAYS_PER_WEEK
            val first = today.minusDays(back.toLong())
            return (0 until DAYS_PER_WEEK).map { first.plusDays(it.toLong()) }
        }

    /** `true` pour un jour à venir : en retrait, il ne s'ouvre pas. */
    fun isFuture(date: LocalDate): Boolean = date.isAfter(today)
}

private const val DAYS_PER_WEEK = 7
