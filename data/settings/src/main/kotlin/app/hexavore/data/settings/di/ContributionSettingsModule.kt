package app.hexavore.data.settings.di

import android.content.Context
import android.content.SharedPreferences
import app.hexavore.data.settings.SecretCipher
import app.hexavore.data.settings.StoredContributionSettings
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.food.ContributionSettings
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton

/**
 * Le compte Open Food Facts, dans son propre fichier. Le chiffrement vient de
 * [AiSettingsModule].
 */
@Module
@InstallIn(SingletonComponent::class)
internal object ContributionSettingsModule {
    @Provides
    @Singleton
    @Named(CONTRIBUTION_PREFERENCES)
    fun preferences(@ApplicationContext context: Context): SharedPreferences =
        context.getSharedPreferences(CONTRIBUTION_PREFERENCES_FILE, Context.MODE_PRIVATE)

    /** Le type concret, pour `ErasureModule`. */
    @Provides
    @Singleton
    fun stored(
        @Named(CONTRIBUTION_PREFERENCES) preferences: SharedPreferences,
        cipher: SecretCipher,
        dispatchers: DispatcherProvider,
    ): StoredContributionSettings = StoredContributionSettings(preferences, cipher, dispatchers)

    @Provides
    fun contribution(stored: StoredContributionSettings): ContributionSettings = stored
}

/** Distinct des clés d'IA : on oublie l'un sans perdre l'autre. */
private const val CONTRIBUTION_PREFERENCES_FILE = "contribution_settings"

/** `internal` pour `ErasureModule`, qui vide ce fichier. */
internal const val CONTRIBUTION_PREFERENCES = "contribution"
