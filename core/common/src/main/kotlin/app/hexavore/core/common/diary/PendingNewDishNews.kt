package app.hexavore.core.common.diary

import app.hexavore.domain.diary.NewDish
import app.hexavore.domain.diary.NewDishNews
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * La nouvelle d'un plat neuf, en mémoire jusqu'à ce que l'accueil la joue. Un seul
 * emplacement : la dernière chasse la précédente.
 */
@Singleton
class PendingNewDishNews @Inject constructor() : NewDishNews {
    private val pending = MutableStateFlow<NewDish?>(null)

    override fun observe(): Flow<NewDish?> = pending

    override fun announce(dish: NewDish) {
        pending.value = dish
    }

    override fun consume() {
        pending.value = null
    }
}
