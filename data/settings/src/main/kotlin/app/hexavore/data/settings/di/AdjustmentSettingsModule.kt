package app.hexavore.data.settings.di

import android.content.Context
import android.content.SharedPreferences
import app.hexavore.data.settings.StoredAdjustmentSettings
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.goal.AdjustmentSettings
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton

/** Les réponses aux suggestions d'ajustement, dans leur propre fichier, non chiffré. */
@Module
@InstallIn(SingletonComponent::class)
internal object AdjustmentSettingsModule {
    @Provides
    @Singleton
    @Named(ADJUSTMENT_PREFERENCES)
    fun preferences(@ApplicationContext context: Context): SharedPreferences =
        context.getSharedPreferences(ADJUSTMENT_PREFERENCES_FILE, Context.MODE_PRIVATE)

    /** Le type concret, pour `ErasureModule` ; le reste de l'application voit le port. */
    @Provides
    @Singleton
    fun stored(
        @Named(ADJUSTMENT_PREFERENCES) preferences: SharedPreferences,
        dispatchers: DispatcherProvider,
    ): StoredAdjustmentSettings = StoredAdjustmentSettings(preferences, dispatchers)

    @Provides
    fun adjustment(stored: StoredAdjustmentSettings): AdjustmentSettings = stored
}

private const val ADJUSTMENT_PREFERENCES_FILE = "adjustment_settings"

/** `internal` pour `ErasureModule`, qui vide ce fichier. */
internal const val ADJUSTMENT_PREFERENCES = "adjustment"
