package app.hexavore.core.testing

import app.hexavore.domain.diary.NewDish
import app.hexavore.domain.diary.NewDishNews
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * La mécanique de `PendingNewDishNews`, recopiée car les tests des modules d'écran ne
 * voient pas `:core:common`.
 */
class InMemoryNewDishNews : NewDishNews {
    private val pending = MutableStateFlow<NewDish?>(null)

    /** Ce qui attend d'être joué, pour qu'un cas vérifie sans s'abonner. */
    val current: NewDish? get() = pending.value

    override fun observe(): Flow<NewDish?> = pending

    override fun announce(dish: NewDish) {
        pending.value = dish
    }

    override fun consume() {
        pending.value = null
    }
}
