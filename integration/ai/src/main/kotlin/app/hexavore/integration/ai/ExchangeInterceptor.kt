package app.hexavore.integration.ai

import app.hexavore.domain.ai.AiExchange
import app.hexavore.domain.ai.AiExchangeLog
import app.hexavore.domain.time.Clock
import okhttp3.Interceptor
import okhttp3.Response
import okio.Buffer

/**
 * Note chaque échange avec un fournisseur, pour le signalement. Les en-têtes ne sont jamais
 * notés (aucune clé). Le base64 des images est élidé, puis le corps borné. La réponse est
 * lue par [Response.peekBody], qui ne consomme pas le flux.
 */
internal class ExchangeInterceptor(private val log: AiExchangeLog, private val clock: Clock) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val sent = request.body?.let { body ->
            Buffer().also { runCatching { body.writeTo(it) } }.readUtf8()
        }.orEmpty()

        val response = chain.proceed(request)
        val received = runCatching { response.peekBody(PEEK_LIMIT).string() }.getOrElse { "(illisible)" }

        log.record(
            AiExchange(
                at = clock.now(),
                endpoint = request.url.newBuilder().query(null).build().toString(),
                status = response.code,
                request = sent.readable(),
                response = received.readable(),
            ),
        )
        return response
    }
}

/**
 * Celui qui ne retient rien. Un montage qui n'observe pas le dit, plutôt qu'un paramètre
 * par défaut qu'un câblage oublié laisserait passer.
 */
internal val SilentExchanges = Interceptor { chain -> chain.proceed(chain.request()) }

/**
 * Un corps lisible : élider les images, puis couper au milieu en disant ce qui manque. La
 * fin porte la raison d'arrêt et les jetons.
 */
private fun String.readable(): String {
    val elided = BASE64_RUN.replace(this) { "…${it.value.length} caractères élidés…" }
    if (elided.length <= BODY_LIMIT) return elided

    val coupes = elided.length - BODY_HEAD - BODY_TAIL
    return elided.take(BODY_HEAD) + "\n…($coupes caractères coupés ici)…\n" + elided.takeLast(BODY_TAIL)
}

/**
 * Une longue suite base64 : une image. Aucun libellé ni identifiant n'atteint deux cents
 * caractères.
 */
private val BASE64_RUN = Regex("[A-Za-z0-9+/]{200,}={0,2}")

/**
 * De quoi tenir un échange entier, mode approfondi compris : chaque tour renvoie toute la
 * conversation.
 */
private const val BODY_LIMIT = 64_000

/** Ce qu'on garde de la fin quand on coupe. */
private const val BODY_TAIL = BODY_LIMIT / 4

private const val BODY_HEAD = BODY_LIMIT - BODY_TAIL

/**
 * Ce qu'on copie d'une réponse avant de la borner : `peekBody` compte en octets et coupe en
 * silence. Trois octets par `Char`, le pire cas d'UTF-8.
 */
private const val PEEK_LIMIT = 3L * BODY_LIMIT
