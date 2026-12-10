package app.hexavore.di

import app.hexavore.BuildConfig
import app.hexavore.integration.openfoodfacts.ClientIdentity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Qui appelle Open Food Facts : le `versionName` du binaire, que seul `:app` connaît, et
 * l'adresse de l'organisation GitHub.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object OpenFoodFactsIdentityModule {
    @Provides
    @Singleton
    fun identity(): ClientIdentity =
        ClientIdentity("Hexavore/${BuildConfig.VERSION_NAME} (github.com/hexavore-app/hexavore)")
}
