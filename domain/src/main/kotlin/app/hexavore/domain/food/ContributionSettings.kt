package app.hexavore.domain.food

import kotlinx.coroutines.flow.Flow

/**
 * Le compte Open Food Facts et la cible des contributions. Séparé de
 * [FoodContributionTarget] : les réglages écrivent ici sans jamais envoyer.
 */
interface ContributionSettings {
    fun observe(): Flow<ContributionSetup>

    /** Range le compte. Le mot de passe est chiffré ; l'identifiant ne l'est pas. */
    suspend fun save(account: OffAccount)

    /** Oublie le compte. Le bouton de contribution disparaît avec lui. */
    suspend fun forget()

    /**
     * Bascule entre la vraie base et l'instance de test. Un réglage plutôt qu'une variante
     * de compilation, pour vérifier un envoi sans réinstaller.
     */
    suspend fun useSandbox(sandbox: Boolean)
}

/**
 * L'état des réglages de contribution. [sandbox] est éteint par défaut : une contribution
 * vers le bac à sable n'existe pas.
 */
data class ContributionSetup(val account: OffAccount? = null, val sandbox: Boolean = false) {
    /** `true` quand une contribution est possible. Sans compte, le bouton n'apparaît pas. */
    val open: Boolean get() = account?.usable == true
}

/**
 * La contribution à Open Food Facts est-elle proposée ? Non : le code existe et passe ses
 * tests, mais aucun envoi réel n'a été vérifié, et une fiche publiée sous le compte de
 * quelqu'un ne se reprend pas. Passer à `true` la rend (réglages et proposition après
 * création d'une fiche).
 */
const val CONTRIBUTION_OFFERED: Boolean = false
