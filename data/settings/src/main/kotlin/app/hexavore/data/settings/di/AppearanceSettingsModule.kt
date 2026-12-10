package app.hexavore.data.settings.di

import android.content.Context
import android.content.SharedPreferences
import app.hexavore.data.settings.StoredAppearanceSettings
import app.hexavore.data.settings.StoredLanguageSettings
import app.hexavore.domain.appearance.AppearanceSettings
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.language.ContentLanguages
import app.hexavore.domain.language.LanguageSettings
import app.hexavore.domain.language.SystemLanguages
import app.hexavore.domain.usecase.ObserveDishStyle
import app.hexavore.domain.usecase.ObserveGrowthKind
import app.hexavore.domain.usecase.ObserveWeightTrendShown
import app.hexavore.domain.usecase.ShowWeightTrend
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton

/**
 * L'apparence, dans son propre fichier : une préférence d'appareil, qui ne part pas avec
 * les clés d'IA et ne voyage pas dans la sauvegarde.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object AppearanceSettingsModule {
    @Provides
    @Singleton
    @Named(APPEARANCE_PREFERENCES)
    fun preferences(@ApplicationContext context: Context): SharedPreferences =
        context.getSharedPreferences(APPEARANCE_PREFERENCES_FILE, Context.MODE_PRIVATE)

    @Provides
    @Singleton
    fun appearance(
        @Named(APPEARANCE_PREFERENCES) preferences: SharedPreferences,
        dispatchers: DispatcherProvider,
    ): AppearanceSettings = StoredAppearanceSettings(preferences, dispatchers)

    /** La langue, dans le fichier du thème. `@Singleton` : le magasin porte un flux d'état. */
    @Provides
    @Singleton
    fun languageStore(
        @ApplicationContext context: Context,
        @Named(APPEARANCE_PREFERENCES) preferences: SharedPreferences,
        dispatchers: DispatcherProvider,
        systemLanguages: SystemLanguages,
    ): StoredLanguageSettings = StoredLanguageSettings(context, preferences, dispatchers, systemLanguages)

    @Provides
    fun languageSettings(store: StoredLanguageSettings): LanguageSettings = store

    /**
     * La langue en vigueur, par le même objet que le réglage, mais par un autre port : le
     * catalogue ne doit pas pouvoir écrire le réglage.
     */
    @Provides
    fun contentLanguages(store: StoredLanguageSettings): ContentLanguages = store

    /** Le style d'affichage des plats, lu par l'accueil et les réglages. */
    @Provides
    fun observeDishStyle(settings: AppearanceSettings): ObserveDishStyle = ObserveDishStyle(settings)

    /** Ce qui pousse, lu par l'accueil, la progression et les réglages. */
    @Provides
    fun observeGrowthKind(settings: AppearanceSettings): ObserveGrowthKind = ObserveGrowthKind(settings)

    /** La case sous la courbe de poids, et ce qu'elle a retenu. */
    @Provides
    fun observeWeightTrendShown(settings: AppearanceSettings): ObserveWeightTrendShown =
        ObserveWeightTrendShown(settings)

    @Provides
    fun showWeightTrend(settings: AppearanceSettings): ShowWeightTrend = ShowWeightTrend(settings)
}

private const val APPEARANCE_PREFERENCES_FILE = "appearance_settings"

internal const val APPEARANCE_PREFERENCES = "appearance"
