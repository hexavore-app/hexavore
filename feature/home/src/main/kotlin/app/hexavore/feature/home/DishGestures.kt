package app.hexavore.feature.home

import app.hexavore.domain.usecase.CopyDishToDate
import app.hexavore.domain.usecase.DeleteDish
import app.hexavore.domain.usecase.RestoreDish
import app.hexavore.domain.usecase.ToggleDishFavorite
import javax.inject.Inject

/** Les gestes sur un plat déjà écrit : supprimer, modifier, mettre en favori, copier. */
class DishGestures @Inject constructor(
    val deleteDish: DeleteDish,
    val restoreDish: RestoreDish,
    val toggleFavorite: ToggleDishFavorite,
    val copyDish: CopyDishToDate,
)
