package app.hexavore.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.notice.Notice
import app.hexavore.domain.notice.NoticeSettings
import app.hexavore.domain.opening.TipSettings
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderPlan
import app.hexavore.domain.reminder.ReminderSetup
import app.hexavore.domain.usecase.ChooseReminder
import app.hexavore.domain.usecase.ObserveNotices
import app.hexavore.domain.usecase.ObserveReminders
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Les interrupteurs des pastilles, et celles qui sont allumées en ce moment. */
@HiltViewModel
internal class NoticeSettingsViewModel @Inject constructor(
    private val settings: NoticeSettings,
    private val chooseReminder: ChooseReminder,
    /** Les astuces de l'ouverture : elles se taisent d'ici, et s'y rallument. */
    private val tips: TipSettings,
    observeNotices: ObserveNotices,
    observeReminders: ObserveReminders,
) : ViewModel() {
    val uiState: StateFlow<NoticeUiState> =
        combine(
            settings.observe(),
            observeNotices(),
            observeReminders(),
            tips.observe(),
        ) { allumees, actives, rappels, astuces ->
            NoticeUiState(enabled = allumees, active = actives, reminders = rappels, tips = astuces)
        }
            .catch { emit(NoticeUiState()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS), NoticeUiState())

    fun onToggle(notice: Notice, enabled: Boolean) {
        viewModelScope.launch { settings.setEnabled(notice, enabled) }
    }

    fun onToggleTips(enabled: Boolean) {
        viewModelScope.launch { tips.setEnabled(enabled) }
    }

    /** Regler un rappel le replanifie : le cas d'usage s'en charge. */
    fun onToggleReminder(reminder: Reminder, enabled: Boolean) {
        viewModelScope.launch { chooseReminder.setEnabled(reminder, enabled) }
    }

    fun onReminderTime(reminder: Reminder, time: java.time.LocalTime) {
        viewModelScope.launch { chooseReminder.setTime(reminder, time) }
    }

    private companion object {
        const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
    }
}

/** Ce que l'ecran montre. [active] est contenu dans [enabled]. */
internal data class NoticeUiState(
    val enabled: Set<Notice> = Notice.entries.toSet(),
    val active: Set<Notice> = emptySet(),
    /** Les quatre rappels : lesquels sonnent, et a quelle heure. */
    val reminders: ReminderPlan = ReminderPlan(ReminderSetup()),
    /** Les astuces de l'ouverture, allumees ou non. Allumees tant qu'on n'a rien dit. */
    val tips: Boolean = true,
)
