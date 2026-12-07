package app.hexavore.integration.openfoodfacts

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.FieldMap
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST
import retrofit2.http.Url

/**
 * L'écriture, par un script d'édition hérité : autre chemin, autre encodage,
 * authentification. L'URL est un paramètre : bac à sable ou vraie base, selon un réglage.
 */
internal interface ContributionApi {
    /**
     * Ajoute ou met à jour un produit, en formulaire. Le corps porte l'identifiant et le
     * mot de passe. Un [Response] : un refus d'authentification et un refus de contenu se
     * séparent au code HTTP.
     */
    @FormUrlEncoded
    @POST
    suspend fun contribute(@Url url: String, @FieldMap fields: Map<String, String>): Response<ContributionEnvelope>
}

/**
 * La réponse à un envoi. `status` vaut 1 quand la fiche passe ; `status_verbose` est montré
 * tel quel. Les défauts font d'une réponse inattendue un refus sans raison.
 */
@Serializable
internal data class ContributionEnvelope(
    val status: Int = 0,
    @kotlinx.serialization.SerialName("status_verbose") val statusVerbose: String = "",
)

/** Le chemin du script d'édition, relatif à l'instance visée. */
internal const val CONTRIBUTION_PATH = "cgi/product_jqm2.pl"

/**
 * L'instance de test d'Open Food Facts, où un envoi se vérifie sans laisser de fiche
 * publique.
 */
internal const val OPEN_FOOD_FACTS_SANDBOX_URL = "https://world.openfoodfacts.net/"
