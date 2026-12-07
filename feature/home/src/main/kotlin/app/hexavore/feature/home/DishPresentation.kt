package app.hexavore.feature.home

import app.hexavore.domain.appearance.DishDisplayStyle
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.PhotoFile
import app.hexavore.domain.usecase.ObserveDishPhotos
import app.hexavore.domain.usecase.ObserveDishStyle
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Comment l'accueil montre ses plats : le style retenu et les photos. */
class DishPresentation @Inject constructor(
    private val observeDishStyle: ObserveDishStyle,
    private val observeDishPhotos: ObserveDishPhotos,
) {
    fun style(): Flow<DishDisplayStyle> = observeDishStyle()

    fun photos(): Flow<Map<DishId, PhotoFile>> = observeDishPhotos()
}
