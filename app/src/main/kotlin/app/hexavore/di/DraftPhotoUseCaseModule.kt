package app.hexavore.di

import app.hexavore.domain.diary.DishPhotos
import app.hexavore.domain.diary.PhotoSettings
import app.hexavore.domain.usecase.AttachDishPhoto
import app.hexavore.domain.usecase.ChooseDishPhoto
import app.hexavore.domain.usecase.KeptDraftPhoto
import app.hexavore.domain.usecase.OpenDraftPhoto
import app.hexavore.domain.usecase.StageDishPhoto
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Les cas d'usage de l'image d'un brouillon : la déposer, l'ouvrir, la choisir, la rendre
 * après la mort du processus, la ranger avec le plat.
 */
@Module
@InstallIn(SingletonComponent::class)
object DraftPhotoUseCaseModule {
    @Provides
    fun stageDishPhoto(photos: DishPhotos, settings: PhotoSettings): StageDishPhoto = StageDishPhoto(photos, settings)

    @Provides
    fun openDraftPhoto(photos: DishPhotos): OpenDraftPhoto = OpenDraftPhoto(photos)

    @Provides
    fun attachDishPhoto(photos: DishPhotos): AttachDishPhoto = AttachDishPhoto(photos)

    // Sans `PhotoSettings` : un geste explicite l'emporte sur le reglage automatique.
    @Provides
    fun chooseDishPhoto(photos: DishPhotos): ChooseDishPhoto = ChooseDishPhoto(photos)

    /** L'image d'un brouillon rendu apres la mort du processus, si elle est encore la. */
    @Provides
    fun keptDraftPhoto(photos: DishPhotos): KeptDraftPhoto = KeptDraftPhoto(photos)
}
