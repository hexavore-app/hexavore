package app.hexavore.feature.entry

import app.hexavore.domain.diary.EntryDraft
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.usecase.FavoriteOutcome
import app.hexavore.domain.usecase.ProposeFavoriteName
import app.hexavore.domain.usecase.RemoveFavoriteDish
import app.hexavore.domain.usecase.SaveFavoriteDish
import app.hexavore.domain.usecase.UpdateFavoriteDish
import javax.inject.Inject

/** Les trois gestes de l'étoile. */
class DraftFavorites @Inject constructor(
    private val saveFavoriteDish: SaveFavoriteDish,
    private val removeFavoriteDish: RemoveFavoriteDish,
    private val proposeFavoriteName: ProposeFavoriteName,
    private val updateFavoriteDish: UpdateFavoriteDish,
) {
    suspend fun save(draft: EntryDraft, name: String, existing: FavoriteDishId?): FavoriteOutcome =
        saveFavoriteDish(draft, name, existing)

    suspend fun remove(id: FavoriteDishId) = removeFavoriteDish(id)

    /**
     * Réécrit le favori et délie les plats qui le citaient. L'identifiant vient de la
     * route, jamais du brouillon, dont le lien tombe dès qu'une ligne bouge. Un favori
     * disparu est un échec.
     */
    suspend fun rewrite(draft: EntryDraft, id: FavoriteDishId) {
        checkNotNull(updateFavoriteDish(draft, id)) { "Favori disparu pendant la modification." }
    }

    /** Le titre du plat, ou son premier rang libre : « Déjeuner 2 ». Les mots viennent de l'écran. */
    suspend fun propose(base: String, numbered: (String, Int) -> String): String = proposeFavoriteName(base, numbered)
}
