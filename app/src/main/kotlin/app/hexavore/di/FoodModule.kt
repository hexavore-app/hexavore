package app.hexavore.di

import app.hexavore.data.food.RoomBarcodeLookup
import app.hexavore.data.food.RoomFoodCatalog
import app.hexavore.domain.food.BarcodeLookup
import app.hexavore.domain.food.FavoriteFoods
import app.hexavore.domain.food.FoodLookup
import app.hexavore.domain.food.FoodSearch
import app.hexavore.domain.food.FoodStore
import app.hexavore.domain.food.FoodUsage
import app.hexavore.domain.food.RecentFoods
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Le catalogue : sept ports, deux adaptateurs. `RoomFoodCatalog` est `@Singleton` à
 * constructeur injecté : le fournir ici ferait un cycle. Les ports séparés servent les
 * appelants.
 */
@Module
@InstallIn(SingletonComponent::class)
object FoodModule {
    @Provides
    fun foodSearch(catalog: RoomFoodCatalog): FoodSearch = catalog

    @Provides
    fun foodLookup(catalog: RoomFoodCatalog): FoodLookup = catalog

    /** Le seul port du catalogue d'une autre classe : [RoomBarcodeLookup]. */
    @Provides
    fun barcodeLookup(lookup: RoomBarcodeLookup): BarcodeLookup = lookup

    @Provides
    fun recentFoods(catalog: RoomFoodCatalog): RecentFoods = catalog

    @Provides
    fun favoriteFoods(catalog: RoomFoodCatalog): FavoriteFoods = catalog

    @Provides
    fun customFoodStore(catalog: RoomFoodCatalog): FoodStore = catalog

    @Provides
    fun foodUsage(catalog: RoomFoodCatalog): FoodUsage = catalog
}
