package app.hexavore.domain.food

/**
 * Le rayon d'un aliment, parmi huit (les 45 sous-groupes de l'ANSES ne se parcourent pas au
 * pouce). La correspondance est une table versionnée dans `:tooling:ciqual-import`.
 *
 * Dans `:domain` pour que le filtre se teste sur la JVM ; le SQL n'en est que
 * l'accélération. Les fiches qui n'entrent dans aucune case n'ont pas de rayon.
 */
enum class FoodCategory {
    FRUITS,
    LEGUMES,
    FECULENTS,
    VIANDES_POISSONS,
    PRODUITS_LAITIERS,
    BOISSONS,
    DESSERTS,
    SNACKS,
}
