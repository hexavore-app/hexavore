package app.hexavore.data.diary

import app.hexavore.core.database.dao.FoodCitationsDao
import app.hexavore.domain.food.FoodCitations
import app.hexavore.domain.food.FoodId
import javax.inject.Inject

/**
 * Le compte des citations, lu dans le journal. Ici et non dans `:data:food`, pour que le
 * contrat du journal l'éprouve.
 */
class RoomFoodCitations @Inject constructor(private val dao: FoodCitationsDao) : FoodCitations {
    override suspend fun count(id: FoodId): Int = dao.countFor(id.value)
}
