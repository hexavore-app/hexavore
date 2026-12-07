package app.hexavore.domain.usecase

import app.hexavore.domain.appearance.AppearanceSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

/** La tendance est-elle tracée ? Un réglage illisible vaut « oui ». */
class ObserveWeightTrendShown(private val settings: AppearanceSettings) {
    operator fun invoke(): Flow<Boolean> = settings.observeWeightTrend().catch { emit(true) }
}

/** La case sous la courbe : tracer la tendance, ou ne montrer que les pesées. */
class ShowWeightTrend(private val settings: AppearanceSettings) {
    suspend operator fun invoke(shown: Boolean) = settings.setWeightTrend(shown)
}
