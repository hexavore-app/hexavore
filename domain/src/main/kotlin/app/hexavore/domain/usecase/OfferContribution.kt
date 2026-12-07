package app.hexavore.domain.usecase

import app.hexavore.domain.food.CONTRIBUTION_OFFERED
import app.hexavore.domain.food.ContributionOutcome
import app.hexavore.domain.food.ContributionSettings
import app.hexavore.domain.food.FoodContribution
import app.hexavore.domain.food.FoodContributionTarget
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodLookup
import kotlinx.coroutines.flow.first

/**
 * Ce qu'on peut proposer de reverser à Open Food Facts, juste après avoir créé la fiche
 * d'un produit que le scan n'a pas trouvé. La fiche est relue : ce qui part est ce qui a
 * été enregistré.
 */
class OfferContribution(
    private val foods: FoodLookup,
    private val settings: ContributionSettings,
    /**
     * La contribution est-elle proposée ([CONTRIBUTION_OFFERED]) ? Un paramètre, pour que
     * les tests la voient encore.
     */
    private val offered: Boolean = CONTRIBUTION_OFFERED,
) {
    /**
     * @return la contribution à proposer, ou `null` : contribution en réserve (vérifié en
     *   premier), fiche non contribuable, aucun compte, ou fiche illisible. L'écran se
     *   referme alors sans rien dire.
     */
    suspend operator fun invoke(id: FoodId): FoodContribution? {
        if (!offered || !settings.observe().first().open) return null
        return foods.byId(id)?.let(FoodContribution::of)
    }
}

/**
 * L'envoi, une fois que l'utilisateur a dit oui. Le compte est relu ici : il a pu être
 * effacé entre-temps.
 */
class SendContribution(private val target: FoodContributionTarget, private val settings: ContributionSettings) {
    suspend operator fun invoke(contribution: FoodContribution): ContributionOutcome {
        val account = settings.observe().first().account
        return when {
            account == null || !account.usable -> ContributionOutcome.Rejected
            else -> target.contribute(contribution, account)
        }
    }
}
