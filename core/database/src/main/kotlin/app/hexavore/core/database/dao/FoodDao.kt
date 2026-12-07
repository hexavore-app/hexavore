package app.hexavore.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import app.hexavore.core.database.entity.FoodEntity
import kotlinx.coroutines.flow.Flow

/**
 * Le catalogue d'aliments local (quelques centaines de fiches mangées). Recherche en `LIKE`
 * sur `name_search`, sans index plein texte : il donne la correspondance en milieu de mot,
 * sans triggers à tenir. Les marques d'usage sont dans [FoodMarksDao].
 */
@Dao
interface FoodDao {
    /**
     * Un flux : Room relance la requete a chaque ecriture sur `food`, et les resultats
     * suivent.
     */
    /**
     * Sans `LIMIT` : tronquer par `use_count` avant le classement écarterait un meilleur
     * nom. Une requête vide rend tout le catalogue (le mode parcours).
     */
    @Query("SELECT * FROM food WHERE name_search LIKE '%' || :normalisedQuery || '%'")
    fun observeSearch(normalisedQuery: String): Flow<List<FoodEntity>>

    @Query("SELECT * FROM food WHERE id = :id")
    suspend fun byId(id: String): FoodEntity?

    /** L'unicité de `(source, source_ref)` rend ce couple équivalent à une clé. */
    @Query("SELECT * FROM food WHERE source = :source AND source_ref = :reference")
    suspend fun byReference(source: String, reference: String): FoodEntity?

    /**
     * La fiche que ce code-barres désigne. `CIQUAL` est exclue : son `source_ref` est un
     * code de l'ANSES, un autre espace de noms. Un aliment personnel passe devant un
     * produit en cache.
     */
    @Query(
        """
        SELECT * FROM food
        WHERE source_ref = :barcode AND source <> 'CIQUAL'
        ORDER BY CASE source WHEN 'CUSTOM' THEN 0 ELSE 1 END
        LIMIT 1
        """,
    )
    suspend fun byBarcode(barcode: String): FoodEntity?

    @Upsert
    suspend fun upsert(food: FoodEntity)

    @Query("DELETE FROM food WHERE id = :id")
    suspend fun delete(id: String)
}
