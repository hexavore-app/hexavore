package app.hexavore.integration.openfoodfacts

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * L'enveloppe de l'API v2. Le `404` et `status = 0` sont lus tous les deux : la base a déjà
 * changé de convention.
 */
@Serializable
internal data class ProductEnvelope(val status: Int = 0, val product: ProductDto? = null)

/** L'enveloppe de la recherche ; une liste vide est une réponse. */
@Serializable
internal data class SearchEnvelope(val products: List<ProductDto> = emptyList())

/**
 * Un produit d'Open Food Facts. Tout est facultatif : un champ non nul absent ferait
 * échouer tout le décodage.
 */
@Serializable
internal data class ProductDto(
    val code: String? = null,
    @SerialName("product_name") val name: String? = null,
    /**
     * Les noms traduits, un par langue de l'application ; [localisedName] porte le `when`
     * exhaustif.
     */
    @SerialName("product_name_fr") val nameFr: String? = null,
    @SerialName("product_name_en") val nameEn: String? = null,
    val brands: String? = null,
    @SerialName("serving_size") val servingSize: String? = null,
    /** Un nombre ou une chaîne selon les fiches : lu en [JsonElement]. */
    @SerialName("serving_quantity") val servingQuantity: JsonElement? = null,
    val nutriments: NutrimentsDto? = null,
)

/**
 * Les teneurs pour 100 g ou 100 ml, sans distinction : [gramsOfServing] traite les deux
 * pareil. Chacune en [JsonElement] : une forme inattendue n'emporte pas les autres.
 */
@Serializable
internal data class NutrimentsDto(
    @SerialName("energy-kcal_100g") val energyKcal: JsonElement? = null,
    @SerialName("energy-kj_100g") val energyKj: JsonElement? = null,
    @SerialName("energy_100g") val energy: JsonElement? = null,
    @SerialName("proteins_100g") val proteins: JsonElement? = null,
    @SerialName("carbohydrates_100g") val carbohydrates: JsonElement? = null,
    @SerialName("sugars_100g") val sugars: JsonElement? = null,
    @SerialName("fat_100g") val fat: JsonElement? = null,
    @SerialName("fiber_100g") val fiber: JsonElement? = null,
)
