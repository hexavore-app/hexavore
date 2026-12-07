package app.hexavore.domain.usecase

import app.hexavore.domain.appearance.AppearanceSettings
import app.hexavore.domain.appearance.DishDisplayStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Le style d'affichage des plats, lu au même endroit par l'accueil et les réglages. Un
 * réglage illisible rend le simplifié.
 */
class ObserveDishStyle(private val settings: AppearanceSettings) {
    operator fun invoke(): Flow<DishDisplayStyle> = settings
        .observeDishStyle()
        .map { it }
        .catch { emit(DishDisplayStyle.SIMPLE) }
}
