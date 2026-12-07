package app.hexavore.domain.usecase

import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.diary.FavoriteDishes

/**
 * Retire un plat des favoris, depuis l'étoile de l'écran de validation ou la liste des
 * favoris. Les plats qui en venaient restent, sans lien (`ON DELETE SET NULL`).
 */
class RemoveFavoriteDish(private val favorites: FavoriteDishes) {
    suspend operator fun invoke(id: FavoriteDishId) = favorites.delete(id)
}
