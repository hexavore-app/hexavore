package app.hexavore.data.settings.di

import android.content.Context
import android.content.SharedPreferences
import app.hexavore.data.settings.KeystoreCipher
import app.hexavore.data.settings.SecretCipher
import app.hexavore.data.settings.StoredAiCredentials
import app.hexavore.data.settings.StoredAiUsage
import app.hexavore.data.settings.StoredPhotoConsent
import app.hexavore.domain.ai.AiCredentials
import app.hexavore.domain.ai.AiSettings
import app.hexavore.domain.ai.AiUsageLog
import app.hexavore.domain.ai.PhotoConsent
import app.hexavore.domain.concurrency.DispatcherProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton

/** Les ports de l'IA. Le chiffrement et le fichier de préférences restent internes. */
@Module
@InstallIn(SingletonComponent::class)
internal object AiSettingsModule {
    @Provides
    @Singleton
    @Named(AI_PREFERENCES)
    fun preferences(@ApplicationContext context: Context): SharedPreferences =
        context.getSharedPreferences(AI_PREFERENCES_FILE, Context.MODE_PRIVATE)

    @Provides
    @Singleton
    fun cipher(): SecretCipher = KeystoreCipher()

    @Provides
    @Singleton
    fun stored(
        @Named(AI_PREFERENCES) preferences: SharedPreferences,
        cipher: SecretCipher,
        dispatchers: DispatcherProvider,
    ): StoredAiCredentials = StoredAiCredentials(preferences, cipher, dispatchers)

    @Provides
    fun credentials(stored: StoredAiCredentials): AiCredentials = stored

    @Provides
    fun settings(stored: StoredAiCredentials): AiSettings = stored

    /** Le consentement photo, dans le fichier des clés : il part avec elles. */
    @Provides
    @Singleton
    fun photoConsent(
        @Named(AI_PREFERENCES) preferences: SharedPreferences,
        dispatchers: DispatcherProvider,
    ): PhotoConsent = StoredPhotoConsent(preferences, dispatchers)

    /** Le compteur d'usage, dans le même fichier : il compte ce que ces clés ont dépensé. */
    @Provides
    @Singleton
    fun usage(@Named(AI_PREFERENCES) preferences: SharedPreferences, dispatchers: DispatcherProvider): AiUsageLog =
        StoredAiUsage(preferences, dispatchers)
}

/** Un fichier à part, que les règles d'extraction excluent des sauvegardes. */
private const val AI_PREFERENCES_FILE = "ai_settings"

/** `internal` pour `ErasureModule`, qui vide ce fichier. */
internal const val AI_PREFERENCES = "ai"
