package app.hexavore.data.food

import app.hexavore.domain.food.BarcodeLookup
import app.hexavore.domain.food.FavoriteFoods
import app.hexavore.domain.food.FoodLookup
import app.hexavore.domain.food.FoodSearch
import app.hexavore.domain.food.FoodStore
import app.hexavore.domain.food.FoodUsage
import app.hexavore.domain.food.RecentFoods

/**
 * Les sept ports du catalogue réunis pour un test, par délégation. [barcodes] vient d'un
 * second adaptateur des deux côtés.
 */
class FoodCatalogView<T>(implementation: T, barcodes: BarcodeLookup) :
    FoodSearch by implementation,
    FoodLookup by implementation,
    BarcodeLookup by barcodes,
    RecentFoods by implementation,
    FavoriteFoods by implementation,
    FoodStore by implementation,
    FoodUsage by implementation
    where T : FoodSearch,
          T : FoodLookup,
          T : RecentFoods,
          T : FavoriteFoods,
          T : FoodStore,
          T : FoodUsage
