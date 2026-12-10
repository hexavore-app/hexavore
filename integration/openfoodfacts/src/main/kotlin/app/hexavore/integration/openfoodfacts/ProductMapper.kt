package app.hexavore.integration.openfoodfacts

import app.hexavore.domain.food.Barcode
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodSource
import app.hexavore.domain.language.ContentLanguage
import app.hexavore.domain.nutrition.NutrientValues
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.Instant

private const val KJ_PER_KCAL = 4.184

/**
 * La fiche de ce produit, ou `null` sans nom. Une teneur manquante reste inconnue, jamais
 * zéro (les fibres manquent souvent). La date de récupération est posée ici. La référence
 * est le code demandé, pas celui de la réponse : c'est lui que le prochain scan cherchera.
 */
internal fun ProductDto.toFood(barcode: Barcode, id: FoodId, fetchedAt: Instant, language: ContentLanguage): Food? =
    displayName(language)?.let { name ->
        Food(
            id = id,
            source = FoodSource.OFF,
            sourceRef = barcode.value,
            name = name,
            brand = firstBrand(),
            // Un produit emballe n'a pas de rayon.
            category = null,
            per100g = nutriments.toNutrientValues(),
            defaultServingG = defaultServing(),
            isLiquid = servingOf(servingSize)?.liquid,
            fetchedAt = fetchedAt,
        )
    }

/** La même fiche, avec le code de la réponse (recherche par nom). `null` sans code lisible. */
internal fun ProductDto.toFound(id: FoodId, fetchedAt: Instant, language: ContentLanguage): Food? =
    code?.let(Barcode::of)?.let { barcode -> toFood(barcode, id, fetchedAt, language) }

/**
 * Le nom dans la langue en cours, sinon `product_name` (la langue du paquet). Une chaîne
 * vide est absente.
 */
private fun ProductDto.displayName(language: ContentLanguage): String? = localisedName(language)
    ?.trim()
    ?.takeIf(String::isNotEmpty)
    ?: name?.trim()?.takeIf(String::isNotEmpty)

/** Sans branche `else` : une langue de plus ne compile pas sans son champ dans le DTO. */
private fun ProductDto.localisedName(language: ContentLanguage): String? = when (language) {
    ContentLanguage.FRENCH -> nameFr
    ContentLanguage.ENGLISH -> nameEn
}

/** La première marque déclarée, celle du paquet. */
private fun ProductDto.firstBrand(): String? = brands?.substringBefore(',')?.trim()?.takeIf(String::isNotEmpty)

/**
 * La portion de l'emballage, sinon `null` ([Food.defaultServingG]). Une portion nulle est
 * une saisie ratée.
 */
private fun ProductDto.defaultServing(): Double? =
    servingQuantity.asMeasurement()?.takeIf { it > 0.0 } ?: servingOf(servingSize)?.grams

/**
 * Les six teneurs. `energy-kcal_100g` fait foi quand il existe : convertir une valeur déjà
 * en kcal donnerait un quart plausible.
 */
private fun NutrimentsDto?.toNutrientValues(): NutrientValues = NutrientValues(
    kcal = this?.kilocalories(),
    protein = this?.proteins.asMeasurement(),
    carbs = this?.carbohydrates.asMeasurement(),
    sugars = this?.sugars.asMeasurement(),
    fat = this?.fat.asMeasurement(),
    fiber = this?.fiber.asMeasurement(),
)

private fun NutrimentsDto.kilocalories(): Double? = energyKcal.asMeasurement()
    ?: (energyKj.asMeasurement() ?: energy.asMeasurement())?.div(KJ_PER_KCAL)

/** La valeur, nombre ou chaîne. Négative : rejetée. Zéro est une mesure. */
private fun JsonElement?.asMeasurement(): Double? = (this as? JsonPrimitive)
    ?.contentOrNull
    ?.replace(',', '.')
    ?.toDoubleOrNull()
    ?.takeIf { it >= 0.0 }
