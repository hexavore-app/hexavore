package app.hexavore.domain.food

import java.time.Instant

/**
 * Verser au catalogue les fiches d'un plat et noter leur usage, en un appel : sans quoi une
 * entrée désignerait un instant une fiche absente. C'est l'enregistrement qui compte comme
 * usage, pas la sélection dans une liste.
 */
interface FoodUsage {
    /**
     * Écrit [foods] au catalogue si elles n'y sont pas, et note leur usage à [at]. Ne
     * réécrit pas les valeurs d'une fiche déjà connue. Une collection vide est légitime.
     *
     * @return l'identifiant rangé de chaque fiche, depuis celui qu'elle portait (provisoire
     *   pour un résultat de recherche).
     */
    suspend fun remember(foods: Collection<Food>, at: Instant): Map<FoodId, FoodId>
}
