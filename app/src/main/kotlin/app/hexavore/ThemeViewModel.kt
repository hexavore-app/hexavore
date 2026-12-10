package app.hexavore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.appearance.AppearanceSettings
import app.hexavore.domain.appearance.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Le thème, lu pour la racine, le temps de l'activité : un changement se voit tout de
 * suite. `SYSTEM` au départ : le magasin émet aussitôt la valeur lue au démarrage.
 */
@HiltViewModel
internal class ThemeViewModel @Inject constructor(settings: AppearanceSettings) : ViewModel() {
    val mode: StateFlow<ThemeMode> = settings
        .observeTheme()
        .catch { emit(ThemeMode.SYSTEM) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)
}
