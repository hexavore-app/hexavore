package app.hexavore.integration.ai

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url

/**
 * L'API de Gemini. Le modèle est dans l'URL (`models/{modèle}:generateContent`), la clé
 * dans `x-goog-api-key`.
 */
internal interface GeminiApi {
    @POST
    suspend fun generateContent(
        @Url url: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body request: GeminiRequest,
    ): Response<GeminiResponse>
}
