package app.hexavore.domain.diary

import kotlinx.coroutines.flow.Flow

/**
 * Les plats favoris. Port séparé de [DiaryRepository] : le journal fige ses valeurs, un
 * favori suit les fiches qu'il cite.
 */
interface FavoriteDishes {
    /** Tous les favoris, les plus utilisés d'abord. Le filtrage se fait à l'écran. */
    fun observeAll(): Flow<List<FavoriteDish>>

    suspend fun byId(id: FavoriteDishId): FavoriteDish?

    /**
     * Un favori porte-t-il déjà ce nom, à la casse et aux accents près ?
     *
     * @param excluding le favori qu'on renomme.
     */
    suspend fun nameTaken(name: String, excluding: FavoriteDishId? = null): Boolean

    /** Écrit un favori et **remplace** tous ses composants. */
    suspend fun save(favorite: FavoriteDish)

    /** Retire un favori. Les plats qui en venaient restent, sans lien. */
    suspend fun delete(id: FavoriteDishId)

    suspend fun markUsed(id: FavoriteDishId)
}
