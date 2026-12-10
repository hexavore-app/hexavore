package app.hexavore.di

import app.hexavore.BuildConfig
import app.hexavore.data.diary.DishPhotoFiles
import app.hexavore.data.diary.RoomDiaryRepository
import app.hexavore.data.diary.RoomFavoriteDishes
import app.hexavore.data.diary.RoomFoodCitations
import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.DishPhotos
import app.hexavore.domain.diary.FavoriteDishes
import app.hexavore.domain.diary.PhotoBytes
import app.hexavore.domain.food.FoodCitations
import app.hexavore.domain.time.Clock
import app.hexavore.domain.usecase.HideTourSample
import app.hexavore.domain.usecase.ShowTourSample
import app.hexavore.feature.home.tour.TourReplay
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Le journal, lu depuis Room. */
@Module
@InstallIn(SingletonComponent::class)
object DiaryModule {
    @Provides
    @Singleton
    fun diaryRepository(implementation: RoomDiaryRepository): DiaryRepository = implementation

    /** Les plats favoris : un modèle qui suit les fiches vivantes, pas un registre figé. */
    @Provides
    fun favoriteDishes(store: RoomFavoriteDishes): FavoriteDishes = store

    /**
     * Le compte des citations, port du catalogue fourni ici : il se dérive du journal, et
     * le contrat du journal l'éprouve.
     */
    @Provides
    fun foodCitations(citations: RoomFoodCitations): FoodCitations = citations

    /** Les photos des plats, en fichiers nommés par le plat. */
    @Provides
    fun dishPhotos(files: DishPhotoFiles): DishPhotos = files

    /** Les octets d'une photo, pour le signalement : même adaptateur, autre port. */
    @Provides
    fun photoBytes(files: DishPhotoFiles): PhotoBytes = files

    /** Les plats d'exemple du tour, posés dans le vrai dépôt pour que tout les lise. */
    @Provides
    fun showTourSample(diary: DiaryRepository, clock: Clock): ShowTourSample = ShowTourSample(diary, clock)

    @Provides
    fun hideTourSample(diary: DiaryRepository): HideTourSample = HideTourSample(diary)

    /**
     * Le tour se rejoue-t-il à chaque lancement ? Jamais en `release` ; en `debug`, selon
     * [REJOUE_LE_TOUR].
     */
    @Provides
    fun tourReplay(): TourReplay = if (BuildConfig.DEBUG) TourReplay(REJOUE_LE_TOUR) else TourReplay.NEVER
}

/** Le réglage d'essai, sans effet hors `debug`. `false` au repos. */
private const val REJOUE_LE_TOUR = false
