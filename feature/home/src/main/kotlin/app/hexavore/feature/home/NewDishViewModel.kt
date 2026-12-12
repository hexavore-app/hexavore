package app.hexavore.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.diary.NewDish
import app.hexavore.domain.diary.NewDishNews
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Le plat neuf que l'accueil fête à son retour, une fois. */
@HiltViewModel
internal class NewDishViewModel @Inject constructor(private val news: NewDishNews) : ViewModel() {
    val newDish: StateFlow<NewDish?> = news
        .observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MILLIS), null)

    /** Le halo est joué, ou l'écran est parti : la nouvelle ne doit pas revenir. */
    fun onShown() = news.consume()

    private companion object {
        const val SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
    }
}
