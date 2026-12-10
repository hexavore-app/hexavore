package app.hexavore.domain.food

/**
 * L'ordre des résultats : sans lui, « pomme » rendrait la pomme de terre avant la pomme.
 *
 * Pas de BM25 (FTS5 est absent sous `minSdk 26`), et il départagerait mal ces libellés
 * courts : la longueur du nom et l'usage réel le font mieux. Un seul score sert la
 * recherche et le résolveur, pour qu'un candidat classé premier ne soit pas refusé par
 * l'autre.
 */
object FoodRanking {
    /**
     * Le score est calculé une fois par aliment, puis trié : un préfixe de deux lettres
     * rend un millier de lignes.
     */
    fun sort(foods: List<Food>, query: String): List<Food> {
        val normalised = SearchText.normalise(query)
        return foods
            .map { food -> food to score(food, normalised) }
            .sortedWith(compareByDescending<Pair<Food, Double>> { it.second }.thenBy { it.first.name })
            .map { it.first }
    }

    /**
     * Visible pour les tests : c'est elle qui porte la règle.
     *
     * Le meilleur des noms de la fiche, libellé ou nom courant, pesés par la même fonction.
     * Un nom courant ne compte que s'il nomme la requête (égalité, préfixe, mot entier) :
     * sinon « café sucré » rendait le café sans sucres ajoutés.
     */
    fun score(food: Food, normalisedQuery: String): Double {
        val closest = food.commonNames
            .filter { name -> proximity(name, normalisedQuery) > SOMEWHERE }
            .plus(SearchText.normalise(food.name))
            .maxOf { name -> proximity(name, normalisedQuery) * brevity(name) }
        return closest * food.source.weight * familiarity(food)
    }

    /**
     * Le même score ramené dans `[0, 1[` par `s / (s + k)`, qui conserve l'ordre exactement
     * (un test le tient).
     *
     * [SATURATION] place le seuil de 0,75 à un score brut de 1,8 : un nom exact suffit, un
     * préfixe seul non. Provenance et usage y entrent : un aliment déjà mangé franchit le
     * seuil sur un préfixe.
     */
    fun confidence(food: Food, normalisedQuery: String): Double {
        val raw = score(food, normalisedQuery)
        return raw / (raw + SATURATION)
    }

    /**
     * À quel point le nom *est* la requête. Des paliers, pour que « pomme » passe devant
     * « pomme de terre » quelle que soit la longueur. Un préfixe s'arrête à la fin d'un
     * mot : « lait » ne doit pas trouver « Laitue » d'abord.
     */
    private fun proximity(name: String, query: String): Double = when {
        name == query -> EXACT
        name.startsWith("$query ") -> PREFIX
        name.split(' ').any { it == query } -> WHOLE_WORD
        name.startsWith(query) -> PARTIAL
        else -> SOMEWHERE
    }

    /**
     * Le nom court gagne : l'aliment générique porte le plus souvent le nom le plus court
     * de sa famille. Quand ce n'est pas le cas (« Riz blanc, cru »), un nom courant le
     * corrige.
     */
    private fun brevity(name: String): Double = REFERENCE_LENGTH / (REFERENCE_LENGTH + name.length)

    /**
     * Un seul palier pour ce qui a déjà été mangé : cent usages ne doivent pas enterrer un
     * homonyme plus pertinent.
     */
    private fun familiarity(food: Food): Double = if (food.useCount > 0) CONSUMED else 1.0

    /**
     * Le poids d'une provenance. Le produit de marque est dévalorisé : « riz » doit trouver
     * le riz de la table.
     */
    private val FoodSource.weight: Double
        get() = when (this) {
            FoodSource.CUSTOM -> 1.3
            FoodSource.CIQUAL -> 1.0
            FoodSource.OFF -> 0.8
        }

    private const val EXACT = 4.0
    private const val PREFIX = 2.0
    private const val WHOLE_WORD = 1.5

    /** Les lettres de la requête en tête, sans le mot entier : « Laitue » pour « lait ». */
    private const val PARTIAL = 1.25
    private const val SOMEWHERE = 1.0

    private const val CONSUMED = 1.5

    /** Longueur au-delà de laquelle un nom cesse d'être court. En caractères. */
    private const val REFERENCE_LENGTH = 30.0

    /**
     * Le score brut auquel la confiance vaut 0,5. Le déplacer déplace les deux seuils
     * ensemble.
     */
    private const val SATURATION = 0.6
}
