package app.hexavore.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.appearance.AppearanceSettings
import app.hexavore.domain.appearance.DishDisplayStyle
import app.hexavore.domain.appearance.ThemeMode
import app.hexavore.domain.language.LanguageMode
import app.hexavore.domain.language.LanguageSettings
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.usecase.ChooseUnitSystem
import app.hexavore.domain.usecase.ObserveDishStyle
import app.hexavore.domain.usecase.ObserveGrowthKind
import app.hexavore.domain.usecase.ObserveUnitSystem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Ce que l'écran Apparence montre : la langue, le thème, ce qui pousse, les unités, le style. */
internal data class AppearanceUiState(
    val language: LanguageMode = LanguageMode.System,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val units: UnitSystem = UnitSystem.METRIC,
    val dishStyle: DishDisplayStyle = DishDisplayStyle.SIMPLE,
    val growthKind: GrowthKind = GrowthKind.PLANT,
)

/**
 * Les réglages de l'apparence, chacun chez soi : thème et style sur l'appareil, unités dans
 * le profil (elles voyagent dans la sauvegarde), langue dans la plateforme. Un magasin
 * illisible retombe sur les défauts.
 */
@HiltViewModel
internal class AppearanceViewModel @Inject constructor(
    private val settings: AppearanceSettings,
    private val languages: LanguageSettings,
    private val chooseUnits: ChooseUnitSystem,
    observeUnits: ObserveUnitSystem,
    observeDishStyle: ObserveDishStyle,
    observeGrowthKind: ObserveGrowthKind,
) : ViewModel() {
    val uiState: StateFlow<AppearanceUiState> =
        combine(
            languages.observe(),
            settings.observeTheme(),
            observeUnits(),
            observeDishStyle(),
            observeGrowthKind(),
        ) { language, theme, units, style, growth ->
            AppearanceUiState(language = language, theme = theme, units = units, dishStyle = style, growthKind = growth)
        }
            .catch { emit(AppearanceUiState()) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, AppearanceUiState())

    /**
     * Imposer une langue recrée les activités ; le modèle survit, et l'écran revient dans
     * la nouvelle langue.
     */
    fun onLanguage(mode: LanguageMode) {
        viewModelScope.launch { languages.choose(mode) }
    }

    fun onTheme(mode: ThemeMode) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    /** Sans profil, rien ne bouge : on n'invente pas un profil pour y ranger une préférence. */
    fun onUnits(system: UnitSystem) {
        viewModelScope.launch { chooseUnits(system) }
    }

    fun onDishStyle(style: DishDisplayStyle) {
        viewModelScope.launch { settings.setDishStyle(style) }
    }

    /** L'étape ne bouge pas : elle vient du niveau, l'autre dessin la reprend. */
    fun onGrowthKind(kind: GrowthKind) {
        viewModelScope.launch { settings.setGrowthKind(kind) }
    }
}
