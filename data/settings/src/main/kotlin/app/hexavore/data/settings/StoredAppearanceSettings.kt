package app.hexavore.data.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import app.hexavore.domain.appearance.AppearanceSettings
import app.hexavore.domain.appearance.DishDisplayStyle
import app.hexavore.domain.appearance.ThemeMode
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.progress.GrowthKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/**
 * L'apparence, dans son fichier. Lue au démarrage sans suspendre, pour que le thème ne
 * clignote pas. Un nom inconnu retombe sur le défaut. La langue est dans
 * [StoredLanguageSettings], car c'est la plateforme qui l'applique.
 */
internal class StoredAppearanceSettings(
    private val preferences: SharedPreferences,
    private val dispatchers: DispatcherProvider,
) : AppearanceSettings {
    private val theme = MutableStateFlow(preferences.readThemeMode())
    private val dishStyle = MutableStateFlow(preferences.readDishStyle())
    private val growthKind = MutableStateFlow(preferences.readGrowthKind())

    // Allumee par defaut.
    private val weightTrend = MutableStateFlow(preferences.getBoolean(WEIGHT_TREND, true))

    override fun observeTheme(): Flow<ThemeMode> = theme

    override suspend fun setThemeMode(mode: ThemeMode) = withContext(dispatchers.io) {
        preferences.edit { putString(THEME_MODE, mode.name) }
        theme.value = mode
    }

    override fun observeDishStyle(): Flow<DishDisplayStyle> = dishStyle

    override suspend fun setDishStyle(style: DishDisplayStyle) = withContext(dispatchers.io) {
        preferences.edit { putString(DISH_STYLE, style.name) }
        dishStyle.value = style
    }

    override fun observeWeightTrend(): Flow<Boolean> = weightTrend

    override suspend fun setWeightTrend(shown: Boolean) = withContext(dispatchers.io) {
        preferences.edit { putBoolean(WEIGHT_TREND, shown) }
        weightTrend.value = shown
    }

    override fun observeGrowthKind(): Flow<GrowthKind> = growthKind

    override suspend fun setGrowthKind(kind: GrowthKind) = withContext(dispatchers.io) {
        preferences.edit { putString(GROWTH_KIND, kind.name) }
        growthKind.value = kind
    }
}

private fun SharedPreferences.readThemeMode(): ThemeMode {
    val stored = getString(THEME_MODE, null)
    return ThemeMode.entries.firstOrNull { it.name == stored } ?: ThemeMode.SYSTEM
}

private fun SharedPreferences.readDishStyle(): DishDisplayStyle {
    val stored = getString(DISH_STYLE, null)
    return DishDisplayStyle.entries.firstOrNull { it.name == stored } ?: DishDisplayStyle.SIMPLE
}

private fun SharedPreferences.readGrowthKind(): GrowthKind {
    val stored = getString(GROWTH_KIND, null)
    return GrowthKind.entries.firstOrNull { it.name == stored } ?: GrowthKind.PLANT
}

private const val THEME_MODE = "appearance.theme_mode"

private const val DISH_STYLE = "appearance.dish_style"

private const val WEIGHT_TREND = "appearance.weight_trend"

private const val GROWTH_KIND = "appearance.growth_kind"
