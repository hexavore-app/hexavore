package app.hexavore.integration.openfoodfacts

import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.food.ContributionOutcome
import app.hexavore.domain.food.FoodContribution
import app.hexavore.domain.food.FoodContributionTarget
import app.hexavore.domain.food.OffAccount
import app.hexavore.domain.nutrition.Macro
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.IOException

/**
 * La contribution d'une fiche. Pas de nouvel essai automatique : une écriture rejouée est
 * une action sortante ; l'utilisateur rappuie s'il veut.
 *
 * @param sandbox `true` pour viser l'instance de test : un réglage, sans réinstaller.
 * @param liveUrl la vraie base, injectée : en dur, un test partirait sur la base publique.
 * @param sandboxUrl le bac à sable, injecté pour la même raison.
 */
internal class OpenFoodFactsContributor(
    private val api: ContributionApi,
    private val dispatchers: DispatcherProvider,
    private val sandbox: suspend () -> Boolean,
    private val liveUrl: String = OPEN_FOOD_FACTS_BASE_URL,
    private val sandboxUrl: String = OPEN_FOOD_FACTS_SANDBOX_URL,
) : FoodContributionTarget {
    override suspend fun contribute(contribution: FoodContribution, account: OffAccount): ContributionOutcome =
        withContext(dispatchers.io) {
            val base = if (sandbox()) sandboxUrl else liveUrl
            try {
                api.contribute(base + CONTRIBUTION_PATH, contribution.asFields(account)).toOutcome()
            } catch (offline: IOException) {
                offline.toUnreachableContribution()
            }
        }

    /**
     * La réponse traduite. `401` ou `403` : le compte est refusé, inutile de réessayer. Le
     * reste se lit dans `status`.
     */
    private fun Response<ContributionEnvelope>.toOutcome(): ContributionOutcome {
        val envelope = body()
        return when {
            code() in REJECTED_CODES -> ContributionOutcome.Rejected
            !isSuccessful || envelope == null -> ContributionOutcome.Unreachable
            envelope.status == SAVED_STATUS -> ContributionOutcome.Sent
            else -> ContributionOutcome.Refused(envelope.statusVerbose.ifBlank { UNSTATED_REASON })
        }
    }
}

/**
 * La fiche en champs plats, nommés d'après la documentation d'Open Food Facts (les six
 * teneurs sont celles lues en sens inverse). Une valeur inconnue ne part pas : pas de zéro
 * inventé dans une base publique.
 */
private fun FoodContribution.asFields(account: OffAccount): Map<String, String> = buildMap {
    put("user_id", account.userId)
    put("password", account.password)
    put("code", barcode.value)
    put("product_name", name)
    brand?.let { put("brands", it) }
    // Les teneurs sont donnees pour cent grammes, ce que le service ne devine pas.
    put("nutrition_data_per", PER_100G)
    servingGrams?.let { put("serving_size", "${it.asPlainNumber()} g") }

    Macro.entries.forEach { macro ->
        per100g[macro]?.let { value ->
            put("nutriment_${macro.offId}", value.asPlainNumber())
            put("nutriment_${macro.offId}_unit", macro.offUnit)
        }
    }
}

/**
 * Le nom de la teneur chez Open Food Facts. Exhaustif : un champ inconnu serait accepté
 * puis perdu en silence.
 */
private val Macro.offId: String
    get() = when (this) {
        Macro.CALORIES -> "energy-kcal"
        Macro.PROTEIN -> "proteins"
        Macro.CARBS -> "carbohydrates"
        Macro.SUGARS -> "sugars"
        Macro.FAT -> "fat"
        Macro.FIBER -> "fiber"
    }

/** L'énergie en kilocalories, les cinq autres en grammes. */
private val Macro.offUnit: String get() = if (this == Macro.CALORIES) "kcal" else "g"

/**
 * Un nombre de formulaire : point décimal, sans notation scientifique (« 1.0E-4 » se lirait
 * 1).
 */
private fun Double.asPlainNumber(): String = when {
    this == toLong().toDouble() -> toLong().toString()
    else -> java.math.BigDecimal(this).setScale(DECIMALS, java.math.RoundingMode.HALF_UP).stripTrailingZeros()
        .toPlainString()
}

/** Ce qu'on montre quand le service refuse sans dire pourquoi. */
private const val UNSTATED_REASON = "refus sans motif"

/** Hors ligne, DNS muet, connexion coupée : l'écran dit la même chose des trois. */
private fun IOException.toUnreachableContribution(): ContributionOutcome = ContributionOutcome.Unreachable

private const val SAVED_STATUS = 1
private const val PER_100G = "100g"
private const val DECIMALS = 3
private val REJECTED_CODES = setOf(401, 403)
