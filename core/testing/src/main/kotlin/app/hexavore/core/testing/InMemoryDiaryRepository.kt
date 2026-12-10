package app.hexavore.core.testing

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.food.FoodCitations
import app.hexavore.domain.food.FoodId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/**
 * Le journal en mémoire, qui porte aussi [FoodCitations] : le compte se dérive des lignes,
 * comme dans le vrai.
 */
class InMemoryDiaryRepository(initial: List<Dish> = emptyList()) :
    DiaryRepository,
    FoodCitations {
    private val state = MutableStateFlow(initial)

    /** Le contenu courant, pour qu'un test vérifie ce qui a été écrit. */
    val dishes: List<Dish> get() = state.value

    /**
     * L'échec que la prochaine opération produira, ou `null`. Lu à chaque appel, pour qu'un
     * test rétablisse la lecture.
     */
    var failure: Throwable? = null

    override fun observeDay(date: LocalDate): Flow<List<Dish>> {
        failure?.let { cause -> return flow { throw cause } }
        return state.asStateFlow().map { dishes ->
            dishes
                .filter { it.date == date }
                .sortedBy { it.loggedAt }
        }
    }

    /** Bornes incluses, comme le vrai. */
    override fun observeRange(from: LocalDate, to: LocalDate): Flow<List<Dish>> {
        failure?.let { cause -> return flow { throw cause } }
        return state.asStateFlow().map { dishes ->
            dishes
                .filter { !it.date.isBefore(from) && !it.date.isAfter(to) }
                .sortedWith(compareBy({ it.date }, { it.loggedAt }))
        }
    }

    override suspend fun dish(id: DishId): Dish? {
        failure?.let { throw it }
        return state.value.firstOrNull { it.id == id }
    }

    override suspend fun dishIds(): Set<DishId> {
        failure?.let { throw it }
        return state.value.mapTo(mutableSetOf()) { it.id }
    }

    override suspend fun save(dish: Dish) {
        failure?.let { throw it }
        state.update { dishes -> dishes.filterNot { it.id == dish.id } + dish }
    }

    override suspend fun deleteDish(id: DishId) {
        failure?.let { throw it }
        state.update { dishes -> dishes.filterNot { it.id == id } }
    }

    override suspend fun unlinkFavorite(favorite: FavoriteDishId) {
        failure?.let { throw it }
        // Les lignes ne bougent pas : ce qui tombe est la provenance, pas le repas.
        state.update { dishes ->
            dishes.map { if (it.favoriteId == favorite) it.copy(favoriteId = null) else it }
        }
    }

    /** Compté sur les lignes réellement présentes. */
    override suspend fun count(id: FoodId): Int {
        failure?.let { throw it }
        return state.value.sumOf { dish -> dish.entries.count { it.foodId == id } }
    }

    /** Remplace tout le contenu. Les observateurs reçoivent immédiatement la suite. */
    fun setContent(dishes: List<Dish>) {
        state.value = dishes
    }
}
