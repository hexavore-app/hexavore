package app.hexavore.integration.openfoodfacts.di

import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.food.ContributionSettings
import app.hexavore.domain.food.FoodContributionTarget
import app.hexavore.domain.food.ProductSearch
import app.hexavore.domain.food.ProductSource
import app.hexavore.domain.identity.IdGenerator
import app.hexavore.domain.language.ContentLanguages
import app.hexavore.domain.time.Clock
import app.hexavore.integration.openfoodfacts.ClientIdentity
import app.hexavore.integration.openfoodfacts.ContributionApi
import app.hexavore.integration.openfoodfacts.OPEN_FOOD_FACTS_BASE_URL
import app.hexavore.integration.openfoodfacts.OpenFoodFactsApi
import app.hexavore.integration.openfoodfacts.OpenFoodFactsContributor
import app.hexavore.integration.openfoodfacts.OpenFoodFactsProducts
import app.hexavore.integration.openfoodfacts.contributionApi
import app.hexavore.integration.openfoodfacts.openFoodFactsApi
import app.hexavore.integration.openfoodfacts.openFoodFactsClient
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient
import javax.inject.Singleton

/** Lie les ports du domaine ; le client et l'API restent internes. */
@Module
@InstallIn(SingletonComponent::class)
internal object OpenFoodFactsModule {
    @Provides
    @Singleton
    fun client(identity: ClientIdentity): OkHttpClient = openFoodFactsClient(identity)

    @Provides
    @Singleton
    fun api(client: OkHttpClient): OpenFoodFactsApi = openFoodFactsApi(OPEN_FOOD_FACTS_BASE_URL, client)

    /** Une seule instance pour deux ports. */
    @Provides
    @Singleton
    fun products(
        api: OpenFoodFactsApi,
        languages: ContentLanguages,
        ids: IdGenerator,
        clock: Clock,
        dispatchers: DispatcherProvider,
    ): OpenFoodFactsProducts = OpenFoodFactsProducts(api, languages, ids, clock, dispatchers)

    @Provides
    fun productSource(products: OpenFoodFactsProducts): ProductSource = products

    @Provides
    fun productSearch(products: OpenFoodFactsProducts): ProductSearch = products

    /** L'écriture, sur le même client que la lecture (l'identification comprise). */
    @Provides
    @Singleton
    fun contributionApi(client: OkHttpClient): ContributionApi = contributionApi(OPEN_FOOD_FACTS_BASE_URL, client)

    /** La cible de contribution, qui relit le réglage à chaque envoi. */
    @Provides
    @Singleton
    fun contributionTarget(
        api: ContributionApi,
        settings: ContributionSettings,
        dispatchers: DispatcherProvider,
    ): FoodContributionTarget = OpenFoodFactsContributor(
        api = api,
        dispatchers = dispatchers,
        sandbox = { settings.observe().first().sandbox },
    )
}
