package app.hexavore.integration.openfoodfacts

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Ce que l'application dit d'elle-même à Open Food Facts : `Hexavore/<version>
 * (github.com/hexavore-app/hexavore)`. Fourni par `:app`, qui a la version. Une `data
 * class` : Dagger décore le nom des fonctions qui prennent une `value class`, et la
 * génération échoue.
 */
data class ClientIdentity(val userAgent: String)

/**
 * L'en-tête obligatoire, sur toutes les requêtes : Open Food Facts bloque les clients
 * anonymes, et le refus ressemble à une panne réseau.
 */
internal class UserAgentInterceptor(private val identity: ClientIdentity) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response = chain.proceed(
        chain.request()
            .newBuilder()
            .header("User-Agent", identity.userAgent)
            .build(),
    )
}
