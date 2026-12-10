package app.hexavore.domain.usecase

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.DishId

/**
 * Retire un plat entier et ses lignes. Un `:feature` ne voit que des cas d'usage, même pour
 * un seul appel de port.
 */
class DeleteDish(private val diary: DiaryRepository) {
    suspend operator fun invoke(id: DishId) = diary.deleteDish(id)
}
