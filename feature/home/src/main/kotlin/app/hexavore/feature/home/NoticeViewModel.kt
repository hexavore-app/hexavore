package app.hexavore.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.notice.Notice
import app.hexavore.domain.usecase.ObserveNotices
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Ce qui mérite une pastille sur l'accueil, à part de `HomeViewModel` : d'autres sources
 * que la journée. Un flux qui échoue ne fait pas tomber l'accueil.
 */
@HiltViewModel
internal class NoticeViewModel @Inject constructor(observeNotices: ObserveNotices) : ViewModel() {
    val notices: StateFlow<Set<Notice>> = observeNotices()
        .catch { emit(emptySet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS), emptySet())

    private companion object {
        const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
    }
}
