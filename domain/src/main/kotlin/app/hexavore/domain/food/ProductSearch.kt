package app.hexavore.domain.food

/**
 * La recherche **par nom** dans la source distante. Jamais automatique : offerte en
 * dernière ligne de résultats, elle attend qu'on la touche. Aucune exception ne franchit ce
 * port.
 */
fun interface ProductSearch {
    suspend fun byName(query: String, limit: Int): ProductResults
}

/** Ce que la recherche distante peut répondre. Une liste vide est une réponse. */
sealed interface ProductResults {
    /**
     * Les fiches trouvées, avec un identifiant provisoire. Sans code-barres lisible, un
     * produit n'y figure pas : il ne pourrait ni se mettre en cache ni se rescanner.
     */
    data class Found(val products: List<Food>) : ProductResults

    /** La question n'a pas pu être posée : hors ligne, ou le service refuse. */
    data object Unreachable : ProductResults
}
