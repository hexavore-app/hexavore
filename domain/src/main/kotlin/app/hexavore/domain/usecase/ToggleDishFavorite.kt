package app.hexavore.domain.usecase

import app.hexavore.domain.diary.Dish

/**
 * Met un plat en favori ou l'en retire (appui long à l'accueil). Le favori d'abord, le lien
 * ensuite. Le retrait laisse la base délier (`ON DELETE SET NULL`).
 */
class ToggleDishFavorite(
    private val drafts: GetDishDraft,
    private val update: UpdateDish,
    private val save: SaveFavoriteDish,
    private val remove: RemoveFavoriteDish,
) {
    /**
     * @param name le nom du favori à créer, ignoré si le plat en a déjà un.
     * @return `null` s'il n'y a rien à signaler.
     */
    suspend operator fun invoke(dish: Dish, name: String?): FavoriteOutcome? {
        val existing = dish.favoriteId
        return when {
            existing != null -> remove(existing).let { null }
            name == null -> null
            else -> attach(dish, name)
        }
    }

    /** `null` quand le plat a disparu entre l'appui long et l'écriture. */
    private suspend fun attach(dish: Dish, name: String): FavoriteOutcome? {
        val draft = drafts(dish.id) ?: return null
        return save(draft, name).also { outcome ->
            if (outcome is FavoriteOutcome.Saved) update(draft.copy(favoriteId = outcome.id))
        }
    }
}
