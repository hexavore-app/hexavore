package app.hexavore.di

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.FavoriteDishes
import app.hexavore.domain.diary.NewDishNews
import app.hexavore.domain.diary.SelectedDay
import app.hexavore.domain.food.FoodUsage
import app.hexavore.domain.goal.Goals
import app.hexavore.domain.identity.IdGenerator
import app.hexavore.domain.time.Clock
import app.hexavore.domain.usecase.CopyDishToDate
import app.hexavore.domain.usecase.CreateDraft
import app.hexavore.domain.usecase.DeleteDish
import app.hexavore.domain.usecase.GetCalendar
import app.hexavore.domain.usecase.GetDaySummary
import app.hexavore.domain.usecase.GetDishDraft
import app.hexavore.domain.usecase.LogDish
import app.hexavore.domain.usecase.RestoreDish
import app.hexavore.domain.usecase.SaveDraft
import app.hexavore.domain.usecase.UpdateDish
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Les cas d'usage du journal, montés ici : `:domain` ne connaît pas Hilt. Pas de
 * singletons, ils sont sans état.
 */
@Module
@InstallIn(SingletonComponent::class)
object DomainModule {
    @Provides
    fun getDaySummary(diary: DiaryRepository, goals: Goals, clock: Clock): GetDaySummary =
        GetDaySummary(diary, goals, clock)

    /** Le calendrier, sans horloge : l'appelant donne les bornes du mois qu'il affiche. */
    @Provides
    fun getCalendar(diary: DiaryRepository, goals: Goals): GetCalendar = GetCalendar(diary, goals)

    @Provides
    fun getDishDraft(diary: DiaryRepository, ids: IdGenerator, clock: Clock): GetDishDraft =
        GetDishDraft(diary, ids, clock)

    @Provides
    fun createDraft(clock: Clock, ids: IdGenerator, selected: SelectedDay): CreateDraft =
        CreateDraft(clock, ids, selected)

    @Provides
    fun logDish(
        diary: DiaryRepository,
        foods: FoodUsage,
        favorites: FavoriteDishes,
        clock: Clock,
        ids: IdGenerator,
    ): LogDish = LogDish(diary, foods, favorites, clock, ids)

    @Provides
    fun updateDish(diary: DiaryRepository, ids: IdGenerator): UpdateDish = UpdateDish(diary, ids)

    @Provides
    fun saveDraft(log: LogDish, update: UpdateDish, news: NewDishNews): SaveDraft = SaveDraft(log, update, news)

    @Provides
    fun deleteDish(diary: DiaryRepository): DeleteDish = DeleteDish(diary)

    /** La recopie d'un plat : un autre plat, avec son heure et ses identifiants neufs. */
    @Provides
    fun copyDishToDate(diary: DiaryRepository, clock: Clock, ids: IdGenerator): CopyDishToDate =
        CopyDishToDate(diary, clock, ids)

    @Provides
    fun restoreDish(diary: DiaryRepository): RestoreDish = RestoreDish(diary)
}
