package app.hexavore.di

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.DishPhotos
import app.hexavore.domain.diary.PhotoSettings
import app.hexavore.domain.usecase.ChoosePhotoKeeping
import app.hexavore.domain.usecase.ObserveDishPhotos
import app.hexavore.domain.usecase.ObservePhotoKeeping
import app.hexavore.domain.usecase.PurgeDishPhotos
import app.hexavore.domain.usecase.SweepDishPhotos
import app.hexavore.domain.usecase.WeighDishPhotos
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Les cas d'usage des photos de plats : le dossier et son réglage. L'image d'un brouillon
 * est dans [DraftPhotoUseCaseModule].
 */
@Module
@InstallIn(SingletonComponent::class)
object PhotoUseCaseModule {
    @Provides
    fun observeDishPhotos(photos: DishPhotos): ObserveDishPhotos = ObserveDishPhotos(photos)

    @Provides
    fun sweepDishPhotos(photos: DishPhotos, diary: DiaryRepository): SweepDishPhotos = SweepDishPhotos(photos, diary)

    @Provides
    fun weighDishPhotos(photos: DishPhotos): WeighDishPhotos = WeighDishPhotos(photos)

    @Provides
    fun purgeDishPhotos(photos: DishPhotos): PurgeDishPhotos = PurgeDishPhotos(photos)

    @Provides
    fun observePhotoKeeping(settings: PhotoSettings): ObservePhotoKeeping = ObservePhotoKeeping(settings)

    @Provides
    fun choosePhotoKeeping(settings: PhotoSettings, photos: DishPhotos): ChoosePhotoKeeping =
        ChoosePhotoKeeping(settings, photos)
}
