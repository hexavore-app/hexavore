package app.hexavore.domain.appearance

import app.hexavore.domain.progress.GrowthKind
import kotlinx.coroutines.flow.Flow

/** Le thème choisi. [SYSTEM] est un choix durable, pas une absence de choix. */
enum class ThemeMode {
    LIGHT,
    DARK,

    /** Ce que l'application faisait avant qu'on puisse choisir, et le défaut. */
    SYSTEM,
    ;

    /** Faut-il peindre sombre ? Fonction pure, pour éprouver la règle sans écran. */
    fun isDark(systemIsDark: Boolean): Boolean = when (this) {
        LIGHT -> false
        DARK -> true
        SYSTEM -> systemIsDark
    }
}

/**
 * Les réglages d'apparence. Préférences d'appareil : ils ne voyagent pas dans la
 * sauvegarde, et ne s'effacent pas avec les clés d'IA.
 */
interface AppearanceSettings {
    fun observeTheme(): Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)

    fun observeDishStyle(): Flow<DishDisplayStyle>

    suspend fun setDishStyle(style: DishDisplayStyle)

    /**
     * La tendance est-elle tracée sur la courbe de poids ? Allumée par défaut, réglée sous
     * le graphique.
     */
    fun observeWeightTrend(): Flow<Boolean>

    suspend fun setWeightTrend(shown: Boolean)

    /** Ce qui pousse avec la progression. La plante par défaut. */
    fun observeGrowthKind(): Flow<GrowthKind>

    suspend fun setGrowthKind(kind: GrowthKind)
}

/**
 * Comment l'accueil montre un plat : simplifié (« où j'en suis ») ou détaillé (« de quoi
 * c'était fait »).
 */
enum class DishDisplayStyle {
    /** Titre, heure, calories et les cinq apports, sans la liste des aliments. Le défaut. */
    SIMPLE,

    /** Le simplifié, plus chaque ligne d'aliment : son nom, sa quantité, ses calories. */
    DETAILED,
}
