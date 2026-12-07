package app.hexavore.domain.diary

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Le journal alimentaire, en lecture et en écriture. Observation en [Flow], écritures
 * `suspend`.
 */
interface DiaryRepository {
    /**
     * Les plats d'une journée, du plus ancien au plus récent. Une journée sans saisie rend
     * une liste vide.
     */
    fun observeDay(date: LocalDate): Flow<List<Dish>>

    /**
     * Les plats d'une plage de jours, bornes incluses. Les plats entiers plutôt que des
     * totaux SQL : c'est le domaine qui totalise et retient les valeurs inconnues.
     */
    fun observeRange(from: LocalDate, to: LocalDate): Flow<List<Dish>>

    /** Un plat et ses lignes, ou `null` s'il n'existe plus. */
    suspend fun dish(id: DishId): Dish?

    /** Les identifiants de tous les plats, pour le balayage des photos orphelines. */
    suspend fun dishIds(): Set<DishId>

    /**
     * Écrit un plat et **remplace** toutes ses lignes, atomiquement. Un seul verbe pour
     * créer, modifier et restaurer.
     */
    suspend fun save(dish: Dish)

    suspend fun deleteDish(id: DishId)

    /** Détache de [favorite] les plats qui le citaient. Leurs lignes ne changent pas. */
    suspend fun unlinkFavorite(favorite: FavoriteDishId)
}
