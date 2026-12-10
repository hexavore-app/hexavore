package app.hexavore.feature.entry

import app.hexavore.domain.usecase.CopyDishToDate
import app.hexavore.domain.usecase.DeleteDish
import javax.inject.Inject

/**
 * Ce qui sort de l'écran : les trois gestes confirmés de l'en-tête (copier, supprimer,
 * signaler), et la reprise d'une proposition par le modèle.
 */
class DraftFiling @Inject constructor(
    val copyTo: CopyDishToDate,
    val delete: DeleteDish,
    val reporting: DraftReporting,
    val revising: DraftRevising,
)
