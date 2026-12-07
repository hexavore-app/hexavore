package app.hexavore.domain.resolution

import app.hexavore.domain.ai.EstimatedUnit
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.SearchText
import app.hexavore.domain.language.ContentLanguage

/**
 * Des grammes, depuis ce que le modèle a estimé.
 *
 * Dans l'ordre : la portion nommée de la fiche (« 1 bol » vaut 40 g pour l'un, 50 g pour
 * l'autre), puis le poids donné par le modèle, puis un forfait signalé comme deviné. En
 * `G`, `grams` fait foi sur `quantity`.
 *
 * @param food la fiche visée, ou `null`.
 * @param density en g/ml si on la connaît ; aucune source ne la publie, donc `null` partout
 *   et un millilitre pèse un gramme, signalé.
 */
fun convertToGrams(
    quantity: Double,
    unit: EstimatedUnit,
    language: ContentLanguage,
    food: Food? = null,
    density: Double? = null,
    estimated: Double? = null,
): ConvertedQuantity {
    val perUnit = gramsPerUnit(unit, language, food, density)
    val converti = ConvertedQuantity(grams = quantity * perUnit.grams, guessed = perUnit.guessed)
    val weight = estimated?.takeIf { it > 0.0 } ?: return converti

    return when {
        // En grammes, `grams` fait foi : `quantity` change de sens avec l'unite (un modele
        // y met « 1 »).
        unit == EstimatedUnit.G -> known(weight)

        // Le poids du modele reste une estimation, mais il remplace un forfait.
        perUnit.guessed -> guessed(weight)

        else -> converti
    }
}

/**
 * Ce que pèse **une** unité ; la quantité ne fait que mettre à l'échelle. Une assiette n'a
 * pas de portion de fiche.
 */
private fun gramsPerUnit(
    unit: EstimatedUnit,
    language: ContentLanguage,
    food: Food?,
    density: Double?,
): ConvertedQuantity {
    val words = language.portionWords
    return when (unit) {
        EstimatedUnit.G -> known(ONE_GRAM)
        EstimatedUnit.ML -> density?.let(::known) ?: guessed(DEFAULT_DENSITY)
        EstimatedUnit.PIECE -> food.pieceWeight()
        EstimatedUnit.SLICE -> food.portionOr(words.slice, DEFAULT_SLICE_G)
        EstimatedUnit.TBSP -> food.portionOr(words.tablespoon, DEFAULT_TBSP_G * densityOr(density))
        EstimatedUnit.TSP -> food.portionOr(words.teaspoon, DEFAULT_TSP_G * densityOr(density))
        EstimatedUnit.BOWL -> food.portionOr(words.bowl, DEFAULT_BOWL_G)
        EstimatedUnit.PLATE -> guessed(DEFAULT_PLATE_G)
        EstimatedUnit.GLASS -> food.portionOr(words.glass, DEFAULT_GLASS_G * densityOr(density))
    }
}

/**
 * La portion de la fiche qui nomme cette unité (comparée normalisée, mot entier), sinon le
 * forfait.
 */
private fun Food?.portionOr(label: String, fallbackGrams: Double): ConvertedQuantity = this
    ?.servings
    ?.firstOrNull { SearchText.normalise(it.label).contains(label) }
    ?.let { known(it.grams) }
    ?: guessed(fallbackGrams)

/**
 * Ce que pèse « une pièce » : portion par défaut, première portion, quantité proposée,
 * sinon 100 g deviné.
 */
private fun Food?.pieceWeight(): ConvertedQuantity {
    val fromServings = (this?.defaultServing ?: this?.servings?.firstOrNull())?.grams
    val fromFood = fromServings ?: this?.defaultServingG

    return if (fromFood == null) guessed(DEFAULT_PIECE_G) else known(fromFood)
}

private fun densityOr(density: Double?) = density ?: DEFAULT_DENSITY

private fun known(grams: Double) = ConvertedQuantity(grams, guessed = false)

private fun guessed(grams: Double) = ConvertedQuantity(grams, guessed = true)

/** Un gramme est un gramme : jamais marqué deviné. */
private const val ONE_GRAM = 1.0

/** Un millilitre pèse un gramme, faute de mieux — et c'est toujours une supposition. */
private const val DEFAULT_DENSITY = 1.0

// Les forfaits, appliqués quand la fiche ne dit rien, et signales.
private const val DEFAULT_PIECE_G = 100.0
private const val DEFAULT_SLICE_G = 30.0
private const val DEFAULT_TBSP_G = 15.0
private const val DEFAULT_TSP_G = 5.0
private const val DEFAULT_BOWL_G = 250.0
private const val DEFAULT_PLATE_G = 350.0
private const val DEFAULT_GLASS_G = 200.0

/**
 * Les mots qu'une portion de fiche peut nommer, dans la langue du **catalogue** : ils se
 * comparent à `ciqual_serving.label`, ce ne sont pas des libellés d'interface.
 */
private data class PortionWords(
    val slice: String,
    val tablespoon: String,
    val teaspoon: String,
    val bowl: String,
    val glass: String,
)

private val ContentLanguage.portionWords: PortionWords
    get() = when (this) {
        ContentLanguage.FRENCH -> FRENCH_PORTIONS
        ContentLanguage.ENGLISH -> ENGLISH_PORTIONS
    }

// Sous leur forme normalisee, celle de l'index de recherche.
private val FRENCH_PORTIONS =
    PortionWords(
        slice = "tranche",
        tablespoon = "cuillere a soupe",
        teaspoon = "cuillere a cafe",
        bowl = "bol",
        glass = "verre",
    )

/** « tablespoon » et « teaspoon » entiers : « spoon » seul confondrait les deux cuillères. */
private val ENGLISH_PORTIONS =
    PortionWords(
        slice = "slice",
        tablespoon = "tablespoon",
        teaspoon = "teaspoon",
        bowl = "bowl",
        glass = "glass",
    )
