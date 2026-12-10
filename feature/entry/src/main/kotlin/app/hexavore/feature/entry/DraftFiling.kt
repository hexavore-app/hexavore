package app.hexavore.feature.entry

import app.hexavore.domain.usecase.CopyDishToDate
import app.hexavore.domain.usecase.DeleteDish
import javax.inject.Inject

/**
 * Les trois gestes de l'en-tête qui sortent de l'écran (copier, supprimer, signaler), tous
 * confirmés.
 */
class DraftFiling @Inject constructor(
    val copyTo: CopyDishToDate,
    val delete: DeleteDish,
    val reporting: DraftReporting,
)
