package app.hexavore.di

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.goal.AdjustmentSettings
import app.hexavore.domain.goal.Goals
import app.hexavore.domain.identity.IdGenerator
import app.hexavore.domain.profile.Profiles
import app.hexavore.domain.profile.WeightLog
import app.hexavore.domain.time.Clock
import app.hexavore.domain.usecase.CalculateDailyGoal
import app.hexavore.domain.usecase.DeleteWeight
import app.hexavore.domain.usecase.GetWeightTrend
import app.hexavore.domain.usecase.RecordWeight
import app.hexavore.domain.usecase.RespondToAdjustment
import app.hexavore.domain.usecase.RestoreWeight
import app.hexavore.domain.usecase.ReviseGoal
import app.hexavore.domain.usecase.SuggestGoalAdjustment
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Les cas d'usage de l'objectif et du journal de poids. */
@Module
@InstallIn(SingletonComponent::class)
object GoalUseCaseModule {
    @Provides
    fun calculateDailyGoal(clock: Clock): CalculateDailyGoal = CalculateDailyGoal(clock)

    @Provides
    fun getWeightTrend(weights: WeightLog, goals: Goals): GetWeightTrend = GetWeightTrend(weights, goals)

    /** La taille du profil juge la pesee avant qu'elle s'ecrive. */
    @Provides
    fun recordWeight(weights: WeightLog, profiles: Profiles, clock: Clock): RecordWeight =
        RecordWeight(weights, profiles, clock)

    /** Retirer une pesee, puis la rendre pendant la barre d'annulation. */
    @Provides
    fun deleteWeight(weights: WeightLog): DeleteWeight = DeleteWeight(weights)

    @Provides
    fun restoreWeight(weights: WeightLog): RestoreWeight = RestoreWeight(weights)

    /**
     * L'adaptation hebdomadaire : pesées (pente), journal (adhérence), objectif (cap),
     * profil (dépense) et réglages (silence après une réponse).
     */
    @Suppress("LongParameterList")
    @Provides
    fun suggestGoalAdjustment(
        weights: WeightLog,
        diary: DiaryRepository,
        goals: Goals,
        profiles: Profiles,
        settings: AdjustmentSettings,
        clock: Clock,
    ): SuggestGoalAdjustment = SuggestGoalAdjustment(weights, diary, goals, profiles, settings, clock)

    @Provides
    fun respondToAdjustment(
        goals: Goals,
        settings: AdjustmentSettings,
        ids: IdGenerator,
        clock: Clock,
    ): RespondToAdjustment = RespondToAdjustment(goals, settings, ids, clock)

    @Provides
    fun reviseGoal(profiles: Profiles, weights: WeightLog, goals: Goals, clock: Clock, ids: IdGenerator): ReviseGoal =
        ReviseGoal(profiles, weights, goals, clock, ids)
}
