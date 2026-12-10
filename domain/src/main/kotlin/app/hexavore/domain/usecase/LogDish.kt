package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntryDraft
import app.hexavore.domain.diary.FavoriteDishes
import app.hexavore.domain.diary.toEntries
import app.hexavore.domain.food.FoodUsage
import app.hexavore.domain.identity.IdGenerator
import app.hexavore.domain.time.Clock

/**
 * Enregistre un brouillon comme un **nouveau** plat. L'heure vient de l'horloge, la journée
 * du brouillon (un dîner noté à 0 h 30 appartient à la veille). Les fiches sont marquées
 * utilisées ici, pas au choix dans la recherche : « Récents » dit ce qu'on mange.
 */
class LogDish(
    private val diary: DiaryRepository,
    private val foodUsage: FoodUsage,
    private val favorites: FavoriteDishes,
    private val clock: Clock,
    private val ids: IdGenerator,
) {
    /** @throws IllegalArgumentException si le brouillon est incomplet. */
    suspend operator fun invoke(draft: EntryDraft): DishId {
        require(draft.saveable) { "Brouillon incomplet : chaque ligne demande un nom, une quantite et une energie." }

        val id = DishId(ids.next())
        val now = clock.now()

        // Les fiches avant le plat : la base refuse une entree vers une fiche absente. Rend
        // les identifiants ranges.
        val placed = foodUsage.remember(draft.foods, now)

        // Un favori rejoue remonte dans la liste a l'enregistrement, pas au choix.
        draft.favoriteId?.let { favorites.markUsed(it) }

        diary.save(
            Dish(
                id = id,
                date = draft.date,
                source = draft.source,
                loggedAt = now,
                entries = draft.toEntries(id, ids, placed),
                favoriteId = draft.favoriteId,
                // Un plat sans titre s'appelle du nom de son moment, traduit a l'affichage.
                title = draft.title?.trim()?.takeIf { it.isNotEmpty() },
                moment = draft.moment,
            ),
        )
        return id
    }
}
