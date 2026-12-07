package app.hexavore.data.settings.di

import android.content.SharedPreferences
import app.hexavore.data.settings.StoredDeepAnalysisSettings
import app.hexavore.domain.ai.DeepAnalysisSettings
import app.hexavore.domain.concurrency.DispatcherProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton

/**
 * Les façons d'analyser, dans le fichier des réglages d'IA : effacer ses clés les remet à
 * zéro.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object AnalysisModesModule {
    /** Le type concret, pour `ErasureModule`. */
    @Provides
    @Singleton
    fun storedDeep(
        @Named(AI_PREFERENCES) preferences: SharedPreferences,
        dispatchers: DispatcherProvider,
    ): StoredDeepAnalysisSettings = StoredDeepAnalysisSettings(preferences, dispatchers)

    @Provides
    fun deepAnalysis(stored: StoredDeepAnalysisSettings): DeepAnalysisSettings = stored
}
