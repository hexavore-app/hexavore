package app.hexavore.domain.food

import kotlinx.coroutines.flow.Flow

/** Les aliments épinglés : choisis, là où [RecentFoods] est constaté. */
interface FavoriteFoods {
    fun observeFavorites(): Flow<List<Food>>

    suspend fun setFavorite(id: FoodId, favorite: Boolean)
}
