package app.hexavore.domain.food

import kotlinx.coroutines.flow.Flow

/**
 * Chercher un aliment par son nom, dans la table de l'ANSES et le catalogue local fusionnés
 * et classés.
 *
 * Garanti : ce qu'on mange vraiment passe devant, accents et casse sont sans effet, la
 * liste est bornée par [limit]. Le seuil de deux caractères et l'anti-rebond appartiennent
 * à l'écran : le résolveur cherche avec un mot complet.
 */
interface FoodSearch {
    /**
     * Les aliments que [query] et [filter] retiennent, en flux : épingler ou supprimer une
     * fiche met les résultats à jour. Une requête vide avec un filtre parcourt un rayon ;
     * vides tous les deux, rien. Rien trouvé rend une liste vide.
     */
    fun search(query: String, filter: FoodFilter = FoodFilter.NONE, limit: Int): Flow<List<Food>>
}
