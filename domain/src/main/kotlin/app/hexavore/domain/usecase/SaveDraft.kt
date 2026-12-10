package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntryDraft

/**
 * Enregistre un brouillon : [LogDish] s'il est neuf, [UpdateDish] s'il désigne un plat. Le
 * brouillon décide, pas l'écran.
 */
class SaveDraft(private val log: LogDish, private val update: UpdateDish) {
    /**
     * @return le plat écrit, ou `null` si le brouillon vidé l'a supprimé (pour ne pas lui
     *   ranger de photo).
     */
    suspend operator fun invoke(draft: EntryDraft): DishId? = when {
        !draft.editing -> log(draft)
        draft.emptying -> null.also { update(draft) }
        else -> draft.dishId.also { update(draft) }
    }
}
