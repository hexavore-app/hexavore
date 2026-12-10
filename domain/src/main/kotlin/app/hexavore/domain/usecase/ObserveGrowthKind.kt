package app.hexavore.domain.usecase

import app.hexavore.domain.appearance.AppearanceSettings
import app.hexavore.domain.progress.GrowthKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

/**
 * Ce qui pousse, lu au même endroit par l'accueil, la progression et les réglages. Un
 * réglage illisible rend la plante.
 */
class ObserveGrowthKind(private val settings: AppearanceSettings) {
    operator fun invoke(): Flow<GrowthKind> = settings
        .observeGrowthKind()
        .catch { emit(GrowthKind.PLANT) }
}
