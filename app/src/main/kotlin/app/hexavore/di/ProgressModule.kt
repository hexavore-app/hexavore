package app.hexavore.di

import app.hexavore.data.progress.RoomProgressStore
import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.goal.Goals
import app.hexavore.domain.progress.ProgressStore
import app.hexavore.domain.time.Clock
import app.hexavore.domain.usecase.AdvanceProgress
import app.hexavore.domain.usecase.ClaimBadge
import app.hexavore.domain.usecase.ObserveProgress
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * La progression. Lire et faire avancer sont séparés : un cas d'usage qui ferait les deux
 * se relancerait lui-même.
 */
@Module
@InstallIn(SingletonComponent::class)
object ProgressModule {
    @Provides
    fun progressStore(store: RoomProgressStore): ProgressStore = store

    @Provides
    fun observeProgress(diary: DiaryRepository, goals: Goals, store: ProgressStore, clock: Clock): ObserveProgress =
        ObserveProgress(diary, goals, store, clock)

    @Provides
    fun advanceProgress(store: ProgressStore, clock: Clock): AdvanceProgress = AdvanceProgress(store, clock)

    @Provides
    fun claimBadge(store: ProgressStore): ClaimBadge = ClaimBadge(store)
}
