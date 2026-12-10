package app.hexavore.integration.ai

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url

/**
 * `/v1/chat/completions`, un protocole pour quatre fournisseurs. La clé voyage en
 * `Authorization: Bearer`.
 */
internal interface OpenAiApi {
    @POST
    suspend fun chatCompletions(
        @Url url: String,
        @Header("Authorization") authorization: String,
        @Body request: OpenAiRequest,
    ): Response<OpenAiResponse>
}
