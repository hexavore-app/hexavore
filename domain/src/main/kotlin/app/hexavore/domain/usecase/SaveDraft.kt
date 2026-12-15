package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntryDraft
import app.hexavore.domain.diary.NewDish
import app.hexavore.domain.diary.NewDishNews

/**
 * Enregistre un brouillon : [LogDish] s'il est neuf, [UpdateDish] s'il désigne un plat. Le
 * brouillon décide, pas l'écran. Seul un plat neuf laisse une nouvelle à l'accueil.
 */
class SaveDraft(private val log: LogDish, private val update: UpdateDish, private val news: NewDishNews) {
    /**
     * @return le plat écrit, ou `null` si le brouillon vidé l'a supprimé (pour ne pas lui
     *   ranger de photo).
     */
    suspend operator fun invoke(draft: EntryDraft): DishId? = when {
        !draft.editing -> log(draft).also { news.announce(NewDish(dishId = it, kcal = draft.kcal)) }
        draft.emptying -> null.also { update(draft) }
        else -> draft.dishId.also { update(draft) }
    }
}
