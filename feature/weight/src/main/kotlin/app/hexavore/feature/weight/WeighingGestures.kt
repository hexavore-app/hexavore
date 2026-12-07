package app.hexavore.feature.weight

import app.hexavore.domain.usecase.DeleteWeight
import app.hexavore.domain.usecase.RecordWeight
import app.hexavore.domain.usecase.RestoreWeight
import javax.inject.Inject

/** Les gestes qui écrivent dans le journal de poids : noter, retirer, rendre. */
internal class WeighingGestures @Inject constructor(
    val record: RecordWeight,
    val delete: DeleteWeight,
    val restore: RestoreWeight,
)
