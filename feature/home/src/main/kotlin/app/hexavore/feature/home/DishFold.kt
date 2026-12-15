package app.hexavore.feature.home

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.DishSummary
import java.time.LocalDate

/** Un plat à l'écran, et s'il doit y être : `false` le temps qu'il se replie. */
internal data class FoldingDish(val dish: DishSummary, val state: MutableTransitionState<Boolean>)

/**
 * Les plats à montrer, ceux qui partent compris le temps de leur repli : une suppression se
 * voit, et « Annuler » fait revenir le plat à sa place. Un plat qui arrive après le premier
 * affichage se déplie. Tout repart à chaque journée.
 */
@Composable
internal fun rememberFoldingDishes(date: LocalDate, dishes: List<DishSummary>): List<FoldingDish> {
    val memory = remember(date) { DishFolds() }
    return memory.update(dishes)
}

/**
 * La mémoire du repli : les plats d'avant, et ceux qui partent avec leur rang. Lue en
 * composition : l'état de transition d'un plat replié la relance pour l'oublier.
 */
internal class DishFolds {
    private var last: List<DishSummary>? = null
    private val states = mutableMapOf<DishId, MutableTransitionState<Boolean>>()
    private val leaving = mutableMapOf<DishId, Pair<Int, DishSummary>>()

    fun update(dishes: List<DishSummary>): List<FoldingDish> {
        val previous = last
        val present = dishes.map { it.dish.id }.toSet()
        previous?.forEachIndexed { index, dish ->
            if (dish.dish.id !in present) leaving[dish.dish.id] = index to dish
        }
        present.forEach { leaving.remove(it) }
        // Replie jusqu'au bout : il s'en va pour de bon.
        leaving.keys.filter { states[it]?.let { state -> state.isIdle && !state.currentState } == true }
            .forEach { id ->
                leaving.remove(id)
                states.remove(id)
            }
        last = dishes

        return foldedOrder(dishes, leaving.values).map { dish ->
            val id = dish.dish.id
            val state = states.getOrPut(id) { MutableTransitionState(previous == null) }
            state.targetState = id in present
            FoldingDish(dish, state)
        }
    }
}

/** Les plats présents, et ceux qui se replient remis à leur rang d'avant. */
internal fun foldedOrder(present: List<DishSummary>, leaving: Collection<Pair<Int, DishSummary>>): List<DishSummary> {
    val order = present.toMutableList()
    leaving.sortedBy { it.first }.forEach { (index, dish) -> order.add(index.coerceIn(0, order.size), dish) }
    return order
}
