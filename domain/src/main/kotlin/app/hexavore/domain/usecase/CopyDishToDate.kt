package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntryId
import app.hexavore.domain.identity.IdGenerator
import app.hexavore.domain.time.Clock
import java.time.LocalDate

/**
 * Copie un plat sur un autre jour ; l'original reste. Nouveaux identifiants, noté à
 * l'instant de la copie, sans le lien au favori.
 */
class CopyDishToDate(private val diary: DiaryRepository, private val clock: Clock, private val ids: IdGenerator) {
    /** @return l'identifiant de la copie, ou `null` si le plat d'origine a disparu. */
    suspend operator fun invoke(source: DishId, date: LocalDate): DishId? {
        val original = diary.dish(source) ?: return null
        val copie = DishId(ids.next())

        diary.save(
            original.copy(
                id = copie,
                date = date,
                loggedAt = clock.now(),
                favoriteId = null,
                entries = original.entries.map { it.copy(id = EntryId(ids.next()), dishId = copie) },
            ),
        )
        return copie
    }
}
