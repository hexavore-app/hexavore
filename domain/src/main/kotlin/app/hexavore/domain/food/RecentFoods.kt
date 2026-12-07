package app.hexavore.domain.food

import kotlinx.coroutines.flow.Flow

/**
 * Ce que la recherche montre avant toute frappe : on mange souvent la même chose. Un
 * [Flow], car un plat enregistré ailleurs la réordonne.
 */
interface RecentFoods {
    /**
     * Les [limit] derniers aliments utilisés, du plus récent au plus ancien. Un aliment
     * créé mais jamais servi n'y figure pas.
     */
    fun observeRecent(limit: Int): Flow<List<Food>>
}
