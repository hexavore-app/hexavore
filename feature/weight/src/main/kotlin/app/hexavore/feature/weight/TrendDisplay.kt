package app.hexavore.feature.weight

import app.hexavore.domain.usecase.ObserveWeightTrendShown
import app.hexavore.domain.usecase.ShowWeightTrend
import javax.inject.Inject

/** La case de la tendance : sa lecture et son écriture. */
internal class TrendDisplay @Inject constructor(val observe: ObserveWeightTrendShown, val show: ShowWeightTrend)
