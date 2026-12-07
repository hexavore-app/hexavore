package app.hexavore.integration.ai

import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/**
 * Où va la description d'une requête. Par défaut nulle part ([Silent]) ; un journal
 * n'existe qu'en `debug`.
 */
fun interface NetworkLog {
    fun record(line: String)

    companion object {
        /** Le défaut : rien ne sort. */
        val Silent: NetworkLog = NetworkLog { }
    }
}

/**
 * Une clé d'API ne va jamais dans un journal. On masque la description, pas la requête
 * (sinon l'authentification échoue). Un intercepteur pour tous les fournisseurs. La chaîne
 * de requête est masquée entière : une clé peut y voyager.
 */
internal class RedactionInterceptor(private val log: NetworkLog) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        log.record(request.redacted())
        return chain.proceed(request)
    }
}

private fun Request.redacted(): String = "$method ${url.withoutQuery()} ${headers.redacted()}"

/** L'URL sans ce qui suit le `?`. */
private fun HttpUrl.withoutQuery(): String =
    if (querySize == 0) toString() else newBuilder().query(null).build().toString() + "?…"

private fun Headers.redacted(): String = names().sorted().joinToString(prefix = "[", postfix = "]") { name ->
    "$name: ${if (name.lowercase() in SECRET_HEADERS) "***" else this[name]}"
}

/**
 * Les en-têtes par lesquels une clé voyage, en minuscules : `Authorization` (OpenAI et
 * compatibles), `x-api-key` (Anthropic), `x-goog-api-key` (Gemini).
 */
private val SECRET_HEADERS = setOf("authorization", "x-api-key", "x-goog-api-key")
