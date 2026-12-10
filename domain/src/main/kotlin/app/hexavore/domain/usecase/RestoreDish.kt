package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.Dish

/**
 * Remet un plat tel qu'il était : l'annulation d'une suppression immédiate. Une suppression
 * différée pendant le `Snackbar` disparaîtrait avec un processus tué. Le plat entier, car
 * il a pu partir avec sa dernière ligne.
 */
class RestoreDish(private val diary: DiaryRepository) {
    suspend operator fun invoke(dish: Dish) {
        diary.save(dish)
    }
}
