package app.hexavore.data.diary

import app.hexavore.core.database.dao.CalendarDao
import app.hexavore.core.database.dao.DiaryDao
import app.hexavore.core.database.dao.FavoriteDishDao
import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject

/**
 * Le journal, dans Room. Aucune agrégation en SQL : le domaine totalise et garde les
 * valeurs inconnues. L'horloge ne sert qu'à `created_at` et `updated_at`.
 */
class RoomDiaryRepository @Inject constructor(
    private val dao: DiaryDao,
    private val calendar: CalendarDao,
    private val favorites: FavoriteDishDao,
    private val clock: Clock,
) : DiaryRepository {
    override fun observeDay(date: LocalDate): Flow<List<Dish>> =
        dao.observeDay(date.toString()).map { dishes -> dishes.map { it.toDomain() } }

    override fun observeRange(from: LocalDate, to: LocalDate): Flow<List<Dish>> =
        calendar.observeRange(from.toString(), to.toString()).map { dishes -> dishes.map { it.toDomain() } }

    override suspend fun dish(id: DishId): Dish? = dao.dish(id.value)?.toDomain()

    override suspend fun dishIds(): Set<DishId> = dao.dishIds().mapTo(mutableSetOf(), ::DishId)

    override suspend fun save(dish: Dish) {
        val now = clock.now().toEpochMilli()
        dao.saveDish(dish.toEntity(now), dish.entries.map { it.toEntity(now) })
    }

    override suspend fun deleteDish(id: DishId) = dao.deleteDish(id.value)

    override suspend fun unlinkFavorite(favorite: FavoriteDishId) = favorites.unlinkFromDishes(favorite.value)
}
