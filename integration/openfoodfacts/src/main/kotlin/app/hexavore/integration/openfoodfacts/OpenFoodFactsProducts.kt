package app.hexavore.integration.openfoodfacts

import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.food.Barcode
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.ProductLookup
import app.hexavore.domain.food.ProductResults
import app.hexavore.domain.food.ProductSearch
import app.hexavore.domain.food.ProductSource
import app.hexavore.domain.identity.IdGenerator
import app.hexavore.domain.language.ContentLanguages
import app.hexavore.domain.time.Clock
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.IOException

/** Open Food Facts, vu depuis le domaine. */
internal class OpenFoodFactsProducts(
    private val api: OpenFoodFactsApi,
    private val languages: ContentLanguages,
    private val ids: IdGenerator,
    private val clock: Clock,
    private val dispatchers: DispatcherProvider,
) : ProductSource,
    ProductSearch {
    override suspend fun byBarcode(code: Barcode): ProductLookup = withContext(dispatchers.io) {
        retrying { attemptOnce(code) }
    }

    /**
     * La recherche par nom, sans nouvel essai : elle part d'un tap, et l'on peut retoucher.
     * Une liste vide est une réponse.
     */
    override suspend fun byName(query: String, limit: Int): ProductResults = withContext(dispatchers.io) {
        try {
            val fetchedAt = clock.now()
            api
                .search(terms = query, limit = limit, fields = PRODUCT_FIELDS)
                .body()
                ?.products
                ?.mapNotNull {
                    it.toFound(id = FoodId(ids.next()), fetchedAt = fetchedAt, language = languages.current())
                }
                ?.let(ProductResults::Found)
                ?: ProductResults.Unreachable
        } catch (offline: IOException) {
            offline.toUnreachableSearch()
        }
    }

    /**
     * Une tentative ; `null` veut dire « recommence ». `404` (ou état à zéro) est une
     * réponse ; `429` et `5xx` disent « plus tard ». Une panne réseau n'est pas réessayée.
     */
    private suspend fun attemptOnce(code: Barcode): ProductLookup? = try {
        api.product(code.value, PRODUCT_FIELDS).let { response ->
            if (response.code().retryable) null else response.toLookup(code)
        }
    } catch (offline: IOException) {
        offline.toUnreachable()
    }

    /**
     * Une fiche, ou rien : `404`, état à zéro, ou produit sans nom mènent au même écran de
     * création.
     */
    private fun Response<ProductEnvelope>.toLookup(code: Barcode): ProductLookup {
        val food = body()
            ?.takeIf { envelope -> envelope.status == FOUND_STATUS }
            ?.product
            ?.toFood(
                barcode = code,
                id = FoodId(ids.next()),
                fetchedAt = clock.now(),
                language = languages.current(),
            )

        return food?.let(ProductLookup::Found) ?: ProductLookup.Unknown
    }
}

/**
 * Le retrait exponentiel : trois tentatives, l'attente doublant. Ici plutôt que dans un
 * intercepteur : `delay` suspend (pas de `Thread.sleep`) et se teste en temps virtuel.
 */
private suspend fun retrying(attempt: suspend () -> ProductLookup?): ProductLookup {
    var outcome: ProductLookup? = null
    var made = 0

    while (outcome == null && made < MAX_ATTEMPTS) {
        outcome = attempt()
        made++
        if (outcome == null && made < MAX_ATTEMPTS) delay(FIRST_BACKOFF_MILLIS shl (made - 1))
    }

    // Trois refus : injoignable.
    return outcome ?: ProductLookup.Unreachable
}

/**
 * Hors ligne, DNS muet, coupure : l'écran dit la même chose. La réduction est écrite, pas
 * un `catch` vide.
 */
private fun IOException.toUnreachable(): ProductLookup = ProductLookup.Unreachable

/** Même réduction, pour la recherche. Voir ci-dessus. */
private fun IOException.toUnreachableSearch(): ProductResults = ProductResults.Unreachable

private const val MAX_ATTEMPTS = 3
private const val FIRST_BACKOFF_MILLIS = 300L
private const val FOUND_STATUS = 1
private const val TOO_MANY_REQUESTS = 429
private const val FIRST_SERVER_ERROR = 500

/** Ce qui vaut la peine d'être redemandé : la limite de courtoisie, et les pannes du service. */
private val Int.retryable: Boolean get() = this == TOO_MANY_REQUESTS || this >= FIRST_SERVER_ERROR
