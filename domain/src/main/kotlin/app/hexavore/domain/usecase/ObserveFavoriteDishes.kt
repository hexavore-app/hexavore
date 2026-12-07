package app.hexavore.domain.usecase

import app.hexavore.domain.diary.FavoriteComponent
import app.hexavore.domain.diary.FavoriteDish
import app.hexavore.domain.diary.FavoriteDishes
import app.hexavore.domain.food.FoodLookup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Les plats favoris, avec le nom **actuel** de la fiche de chaque composant (titre court
 * sinon libellé, dans la langue en cours), comme l'éditeur. Le nom figé sert de repli sans
 * fiche ou si la lecture échoue.
 */
class ObserveFavoriteDishes(private val favorites: FavoriteDishes, private val foods: FoodLookup) {
    operator fun invoke(): Flow<List<FavoriteDish>> =
        favorites.observeAll().map { all -> all.map { favorite -> favorite.copy(components = favorite.named()) } }

    private suspend fun FavoriteDish.named(): List<FavoriteComponent> = components.map { component ->
        val live = component.foodId?.let { id -> runCatching { foods.byId(id) }.getOrNull() }
        live?.let { component.copy(name = it.displayName) } ?: component
    }
}
