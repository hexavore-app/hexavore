package app.hexavore.data.settings.di

import android.content.SharedPreferences
import app.hexavore.data.settings.ErasablePreferences
import app.hexavore.data.settings.FlowBackedStores
import app.hexavore.data.settings.StoredAdjustmentSettings
import app.hexavore.data.settings.StoredAiCredentials
import app.hexavore.data.settings.StoredContributionSettings
import app.hexavore.data.settings.StoredDeepAnalysisSettings
import app.hexavore.data.settings.StoredNoticeSettings
import app.hexavore.data.settings.StoredOpeningLedger
import app.hexavore.data.settings.StoredReminderSettings
import app.hexavore.domain.backup.StoredPreferences
import app.hexavore.domain.concurrency.DispatcherProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Qualifier
import javax.inject.Singleton

/** Les fichiers de préférences que l'effacement vide. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class ErasableFiles

/**
 * Ce qu'« Effacer toutes mes données » vide hors du journal. Seul module à connaître tous
 * les fichiers : un nouveau s'ajoute ici, à la main.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object ErasureModule {
    /** La liste des fichiers. */
    @Provides
    @Singleton
    @ErasableFiles
    fun erasableFiles(
        @Named(AI_PREFERENCES) ai: SharedPreferences,
        @Named(ADJUSTMENT_PREFERENCES) adjustment: SharedPreferences,
        @Named(CONTRIBUTION_PREFERENCES) contribution: SharedPreferences,
        @Named(NOTICE_PREFERENCES) notices: SharedPreferences,
        // `@JvmSuppressWildcards` : sans lui, `List<? extends SharedPreferences>` à
        // l'injection ne correspond pas à la fourniture, et Dagger ne trouve rien.
    ): List<@JvmSuppressWildcards SharedPreferences> = listOf(ai, adjustment, contribution, notices)

    /** Les magasins qui portent un flux. */
    @Provides
    @Singleton
    fun flowBackedStores(
        credentials: StoredAiCredentials,
        contribution: StoredContributionSettings,
        adjustment: StoredAdjustmentSettings,
        notices: StoredNoticeSettings,
        deep: StoredDeepAnalysisSettings,
        reminders: StoredReminderSettings,
        openings: StoredOpeningLedger,
    ) = FlowBackedStores(credentials, contribution, adjustment, notices, deep, reminders, openings)

    @Provides
    @Singleton
    fun storedPreferences(
        stores: FlowBackedStores,
        @ErasableFiles files: List<@JvmSuppressWildcards SharedPreferences>,
        dispatchers: DispatcherProvider,
    ): StoredPreferences = ErasablePreferences(stores, files, dispatchers)
}
