package app.hexavore.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.opening.OpeningAnswer
import app.hexavore.domain.opening.OpeningMessage
import app.hexavore.domain.usecase.OpeningMessages
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Le message de cette ouverture et ce qu'on y répond. L'accueil prévient, le cas d'usage
 * décide. Un message reste jusqu'à la réponse (une rotation n'est pas une ouverture). Un
 * échec ne se voit pas.
 */
@HiltViewModel
internal class OpeningMessageViewModel @Inject constructor(private val messages: OpeningMessages) : ViewModel() {
    private val shown = MutableStateFlow<OpeningMessage?>(null)
    val message: StateFlow<OpeningMessage?> = shown.asStateFlow()

    /** Les jours qu'un joker vient de sauver, que le calendrier givre une fois la nouvelle lue. */
    private val frost = MutableStateFlow<Set<LocalDate>>(emptySet())
    val frosting: StateFlow<Set<LocalDate>> = frost.asStateFlow()

    fun onStarted() {
        viewModelScope.launch {
            val next = runCatching { messages.onHomeStarted() }.getOrNull()
            if (shown.value == null) shown.value = next
        }
    }

    fun onStopped() {
        viewModelScope.launch { runCatching { messages.onHomeStopped() } }
    }

    /** Un choix fait sans refermer : la girouette règle ce qui pousse et tourne la page. */
    fun onPick(answer: OpeningAnswer) {
        viewModelScope.launch { runCatching { messages.answer(answer) } }
    }

    /** La boîte se referme d'abord : la réponse s'enregistre ensuite, sans la faire attendre. */
    fun onAnswer(answer: OpeningAnswer) {
        (shown.value as? OpeningMessage.JokerUsed)?.let { frost.value = it.frozen }
        shown.value = null
        viewModelScope.launch { runCatching { messages.answer(answer) } }
    }

    /** Le givre est posé : il ne se rejoue pas. */
    fun onFrosted() {
        frost.value = emptySet()
    }
}
