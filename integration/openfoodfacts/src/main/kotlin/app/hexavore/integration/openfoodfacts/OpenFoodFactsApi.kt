package app.hexavore.integration.openfoodfacts

import app.hexavore.domain.language.ContentLanguage
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * L'API v2 d'Open Food Facts, réduite au nécessaire. Un [Response] : `404`, `429` et `5xx`
 * appellent trois conduites.
 */
internal interface OpenFoodFactsApi {
    @GET("api/v2/product/{barcode}.json")
    suspend fun product(@Path("barcode") barcode: String, @Query("fields") fields: String): Response<ProductEnvelope>

    /**
     * La recherche par nom, sur `cgi/search.pl` : `api/v2/search` n'accepte pas de texte
     * libre.
     */
    @GET("cgi/search.pl")
    suspend fun search(
        @Query("search_terms") terms: String,
        @Query("page_size") limit: Int,
        @Query("fields") fields: String,
        @Query("json") json: Int = 1,
    ): Response<SearchEnvelope>
}

/**
 * Les champs demandés, et rien de plus : une fiche complète pèse des dizaines de
 * kilo-octets.
 */
internal val PRODUCT_FIELDS =
    (
        listOf("code", "product_name") +
            ContentLanguage.entries.map { "product_name_${it.tag}" } +
            listOf("brands", "serving_size", "serving_quantity", "nutriments")
        ).joinToString(",")

/** L'instance publique, celle qui sert toutes les langues. */
internal const val OPEN_FOOD_FACTS_BASE_URL = "https://world.openfoodfacts.org/"
