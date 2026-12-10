package app.hexavore.integration.openfoodfacts

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Le client HTTP, hors du module Hilt : le test monte la même pile, `User-Agent`
 * obligatoire compris.
 */
internal fun openFoodFactsClient(identity: ClientIdentity): OkHttpClient = OkHttpClient.Builder()
    // Plus courts que le defaut d'OkHttp : on attend la fiche debout devant un rayon.
    .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    .addInterceptor(UserAgentInterceptor(identity))
    .build()

internal fun openFoodFactsApi(baseUrl: String, client: OkHttpClient): OpenFoodFactsApi = Retrofit.Builder()
    .baseUrl(baseUrl)
    .client(client)
    .addConverterFactory(LENIENT_JSON.asConverterFactory(JSON_MEDIA_TYPE.toMediaType()))
    .build()
    .create(OpenFoodFactsApi::class.java)

/**
 * La même pile pour l'écriture (l'identification aussi : Open Food Facts bloque les
 * anonymes). Base formelle : l'appel porte son URL.
 */
internal fun contributionApi(baseUrl: String, client: OkHttpClient): ContributionApi = Retrofit.Builder()
    .baseUrl(baseUrl)
    .client(client)
    .addConverterFactory(LENIENT_JSON.asConverterFactory(JSON_MEDIA_TYPE.toMediaType()))
    .build()
    .create(ContributionApi::class.java)

private const val CONNECT_TIMEOUT_SECONDS = 5L
private const val READ_TIMEOUT_SECONDS = 5L
private const val JSON_MEDIA_TYPE = "application/json"

/**
 * `ignoreUnknownKeys` : le service ajoute des clés sans prévenir, et une seule ferait
 * échouer toutes les fiches.
 */
internal val LENIENT_JSON = Json { ignoreUnknownKeys = true }
