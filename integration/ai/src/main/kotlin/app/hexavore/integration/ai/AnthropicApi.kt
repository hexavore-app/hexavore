package app.hexavore.integration.ai

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Url

/**
 * L'API d'Anthropic. L'URL est un paramètre (l'utilisateur peut passer par un relais) :
 * reconstruire `Retrofit` jetterait le pool de connexions. `anthropic-version` est propre à
 * ce fournisseur.
 */
internal interface AnthropicApi {
    @Headers("anthropic-version: $ANTHROPIC_VERSION")
    @POST
    suspend fun messages(
        @Url url: String,
        @Header("x-api-key") apiKey: String,
        @Body request: AnthropicRequest,
    ): Response<AnthropicResponse>
}

/** La version d'API, figée : elle ne suit pas celle des modèles. */
private const val ANTHROPIC_VERSION = "2023-06-01"
