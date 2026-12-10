package app.hexavore.integration.openfoodfacts

/**
 * Une portion lue sur l'emballage : sa masse, et si elle était écrite en volume (seule
 * occasion de l'apprendre).
 */
internal data class Serving(val grams: Double, val liquid: Boolean)

/**
 * La portion de l'emballage en grammes, ou `null`. `serving_size` est libre (« 30g », « 1
 * verre (200 ml) », « 2 biscuits ») : on y cherche la première mesure. Un millilitre vaut
 * un gramme ici : Open Food Facts publie les boissons pour 100 ml sous les clés `_100g`.
 */
internal fun servingOf(text: String?): Serving? = text
    ?.let(MEASURE::find)
    ?.let { match ->
        val amount = match.groupValues[AMOUNT_GROUP].replace(',', '.').toDoubleOrNull()
        val unit = match.groupValues[UNIT_GROUP].lowercase()
        val factor = GRAMS_PER_UNIT[unit]
        if (amount != null && factor != null && amount * factor > 0.0) {
            Serving(grams = amount * factor, liquid = unit in VOLUME_UNITS)
        } else {
            null
        }
    }

private const val AMOUNT_GROUP = 1
private const val UNIT_GROUP = 2

/** L'ordre des unités compte : `kg` avant `g`, `ml` et `cl` avant `l`. */
private val MEASURE = Regex("""(\d+(?:[.,]\d+)?)\s*(kg|g|ml|cl|dl|l)\b""", RegexOption.IGNORE_CASE)

private const val GRAMS_PER_KILO = 1000.0
private const val GRAMS_PER_CENTILITRE = 10.0
private const val GRAMS_PER_DECILITRE = 100.0

private val GRAMS_PER_UNIT: Map<String, Double> = mapOf(
    "g" to 1.0,
    "kg" to GRAMS_PER_KILO,
    "ml" to 1.0,
    "cl" to GRAMS_PER_CENTILITRE,
    "dl" to GRAMS_PER_DECILITRE,
    "l" to GRAMS_PER_KILO,
)

/** Celles qui trahissent une boisson. C'est le seul indice que la fiche en donne. */
private val VOLUME_UNITS = setOf("ml", "cl", "dl", "l")
