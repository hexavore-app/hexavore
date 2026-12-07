package app.hexavore.di

import app.hexavore.domain.food.BarcodeLookup
import app.hexavore.domain.food.ContributionSettings
import app.hexavore.domain.food.FoodContributionTarget
import app.hexavore.domain.food.FoodLookup
import app.hexavore.domain.food.FoodStore
import app.hexavore.domain.food.ProductSource
import app.hexavore.domain.identity.IdGenerator
import app.hexavore.domain.usecase.LookupBarcode
import app.hexavore.domain.usecase.OfferContribution
import app.hexavore.domain.usecase.SaveCustomFood
import app.hexavore.domain.usecase.SendContribution
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Les cas d'usage du catalogue : écrire et lire des fiches. */
@Module
@InstallIn(SingletonComponent::class)
object FoodUseCaseModule {
    @Provides
    fun saveCustomFood(store: FoodStore, ids: IdGenerator): SaveCustomFood = SaveCustomFood(store, ids)

    @Provides
    fun lookupBarcode(catalogue: BarcodeLookup, products: ProductSource, store: FoodStore): LookupBarcode =
        LookupBarcode(catalogue, products, store)

    /** Offrir et contribuer, separes : une lecture et une ecriture sortante. */
    @Provides
    fun offerContribution(foods: FoodLookup, settings: ContributionSettings): OfferContribution =
        OfferContribution(foods, settings)

    @Provides
    fun sendContribution(target: FoodContributionTarget, settings: ContributionSettings): SendContribution =
        SendContribution(target, settings)
}
