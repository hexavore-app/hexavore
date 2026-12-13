package app.hexavore.di

import app.hexavore.BuildConfig
import app.hexavore.domain.ai.AiSettings
import app.hexavore.domain.appearance.AppearanceSettings
import app.hexavore.domain.opening.OpeningContext
import app.hexavore.domain.opening.OpeningLedger
import app.hexavore.domain.opening.OpeningSituations
import app.hexavore.domain.opening.TipSettings
import app.hexavore.domain.report.CrashReports
import app.hexavore.domain.time.Clock
import app.hexavore.domain.tour.TourSettings
import app.hexavore.domain.usecase.ObserveProgress
import app.hexavore.domain.usecase.OpeningMessages
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Le message d'ouverture de l'accueil, qui lit des sources sans rapport entre elles. */
@Module
@InstallIn(SingletonComponent::class)
object OpeningModule {
    @Provides
    fun openingContext(
        ai: AiSettings,
        tour: TourSettings,
        crashes: CrashReports,
        progress: ObserveProgress,
    ): OpeningContext = OpeningSituations(ai, tour, crashes, progress)

    @Provides
    fun openingMessages(
        ledger: OpeningLedger,
        tips: TipSettings,
        context: OpeningContext,
        clock: Clock,
        appearance: AppearanceSettings,
    ): OpeningMessages = OpeningMessages(ledger, tips, context, clock, appearance, installed = BuildConfig.VERSION_CODE)
}
