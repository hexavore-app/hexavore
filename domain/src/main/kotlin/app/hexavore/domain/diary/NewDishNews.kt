package app.hexavore.domain.diary

import kotlinx.coroutines.flow.Flow

/**
 * La nouvelle d'un plat neuf, gardée en mémoire jusqu'à ce que l'accueil l'ait jouée.
 *
 * Un port plutôt qu'un résultat de navigation, comme `KeyAcceptance` : l'écran de
 * validation se referme aussitôt écrit, et c'est l'accueil, revenu au premier plan, qui la
 * dit. Rien sur le disque : après un processus tué, il n'y a plus rien à fêter.
 */
interface NewDishNews {
    /** La nouvelle en attente, ou `null` quand il n'y a rien à dire. */
    fun observe(): Flow<NewDish?>

    /** Un plat neuf vient d'être écrit au journal. */
    fun announce(dish: NewDish)

    /** L'accueil l'a jouée : elle ne doit pas revenir. */
    fun consume()
}

/**
 * Un plat qui vient d'être noté, et ce qu'il ajoute à sa journée. [dishId] désigne sa
 * ligne, qui s'illumine quand on la fait apparaître.
 */
data class NewDish(val dishId: DishId, val kcal: Double)
