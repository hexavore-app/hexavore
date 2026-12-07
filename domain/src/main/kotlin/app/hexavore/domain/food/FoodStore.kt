package app.hexavore.domain.food

/** Le côté **écriture** du catalogue d'aliments. */
interface FoodStore {
    /**
     * Verse la fiche au catalogue si elle n'y est pas, et rend **celle qui y est**
     * (identifiant définitif, compteurs, corrections). Une fiche connue n'est jamais
     * réécrite. Les fiches de l'ANSES n'entrent qu'à leur premier usage.
     */
    suspend fun place(food: Food): Food

    /** Écrit la fiche, qu'elle soit nouvelle ou déjà connue, **en écrasant** ses valeurs. */
    suspend fun save(food: Food): FoodId

    /**
     * Retire la fiche. Les entrées qui la citaient gardent leurs valeurs et leur nom ; seul
     * le lien se défait. Leur nombre se demande à [FoodCitations].
     */
    suspend fun delete(id: FoodId)
}
