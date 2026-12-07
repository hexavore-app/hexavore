package app.hexavore.domain.usecase

import app.hexavore.core.testing.InMemoryFoodCatalog
import app.hexavore.domain.food.ContributionOutcome
import app.hexavore.domain.food.ContributionSettings
import app.hexavore.domain.food.ContributionSetup
import app.hexavore.domain.food.Food
import app.hexavore.domain.food.FoodContribution
import app.hexavore.domain.food.FoodContributionTarget
import app.hexavore.domain.food.FoodId
import app.hexavore.domain.food.FoodSource
import app.hexavore.domain.food.OffAccount
import app.hexavore.domain.nutrition.NutrientValues
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * Quand la contribution se propose, et sous quelle identité. Ne rien proposer n'est jamais
 * une erreur. La réserve passe en premier ; les autres cas éprouvent la proposition
 * ouverte, pour qu'elle revienne juste.
 */
class OfferContributionTest {
    private val settings = FakeContributionSettings()

    /** La proposition telle qu'elle sera le jour où la réserve sera levée. */
    private fun proposer(catalogue: InMemoryFoodCatalog) = OfferContribution(catalogue, settings, offered = true)

    @Test
    fun `tenue en reserve, la contribution ne se propose pas, meme avec un compte`() = runTest {
        // Un compte saisi avant la reserve ne la rouvre pas.
        settings.set(ContributionSetup(account = COMPTE))
        val catalogue = InMemoryFoodCatalog(initial = listOf(TAPENADE))

        assertNull(OfferContribution(catalogue, settings)(TAPENADE.id))
    }

    @Test
    fun `une fiche personnelle scannee se propose`() = runTest {
        settings.set(ContributionSetup(account = COMPTE))
        val catalogue = InMemoryFoodCatalog(initial = listOf(TAPENADE))

        val proposition = proposer(catalogue)(TAPENADE.id)

        assertNotNull(proposition)
        assertEquals("3017620422003", proposition!!.barcode.value)
    }

    @Test
    fun `sans compte, rien n est propose`() = runTest {
        // Pas de compte, pas de proposition.
        settings.set(ContributionSetup(account = null))
        val catalogue = InMemoryFoodCatalog(initial = listOf(TAPENADE))

        assertNull(proposer(catalogue)(TAPENADE.id))
    }

    @Test
    fun `une fiche non contribuable ne se propose pas`() = runTest {
        settings.set(ContributionSetup(account = COMPTE))
        val sansCode = TAPENADE.copy(sourceRef = null)
        val catalogue = InMemoryFoodCatalog(initial = listOf(sansCode))

        assertNull(proposer(catalogue)(sansCode.id))
    }

    @Test
    fun `une fiche absente du catalogue ne se propose pas`() = runTest {
        // Fiche illisible, rien a proposer.
        settings.set(ContributionSetup(account = COMPTE))

        assertNull(proposer(InMemoryFoodCatalog())(FoodId("inconnu")))
    }

    @Test
    fun `la fiche relue fait foi, pas le formulaire`() = runTest {
        // Ce qui part est la fiche relue.
        settings.set(ContributionSetup(account = COMPTE))
        val catalogue = InMemoryFoodCatalog(initial = listOf(TAPENADE.copy(name = "Nom enregistre")))

        assertEquals("Nom enregistre", proposer(catalogue)(TAPENADE.id)!!.name)
    }

    // --- L'envoi ---------------------------------------------------------------

    @Test
    fun `l envoi part sous le compte configure`() = runTest {
        settings.set(ContributionSetup(account = COMPTE))
        val cible = RecordingTarget()

        SendContribution(cible, settings)(CONTRIBUTION)

        assertEquals(COMPTE, cible.account)
    }

    @Test
    fun `un compte efface entre-temps refuse l envoi`() = runTest {
        // Le compte est relu a l'envoi.
        settings.set(ContributionSetup(account = null))
        val cible = RecordingTarget()

        val issue = SendContribution(cible, settings)(CONTRIBUTION)

        assertEquals(ContributionOutcome.Rejected, issue)
        assertNull(cible.account, "et rien n est parti")
    }

    @Test
    fun `un compte a moitie saisi refuse l envoi`() = runTest {
        settings.set(ContributionSetup(account = OffAccount("charly", "")))
        val cible = RecordingTarget()

        assertEquals(ContributionOutcome.Rejected, SendContribution(cible, settings)(CONTRIBUTION))
        assertNull(cible.account)
    }

    private class FakeContributionSettings : ContributionSettings {
        private val setup = MutableStateFlow(ContributionSetup())

        fun set(value: ContributionSetup) {
            setup.value = value
        }

        override fun observe(): Flow<ContributionSetup> = setup

        override suspend fun save(account: OffAccount) {
            setup.value = setup.value.copy(account = account)
        }

        override suspend fun forget() {
            setup.value = setup.value.copy(account = null)
        }

        override suspend fun useSandbox(sandbox: Boolean) {
            setup.value = setup.value.copy(sandbox = sandbox)
        }
    }

    /** Retient ce qu'on lui a demandé d'envoyer, et sous quelle identité. */
    private class RecordingTarget : FoodContributionTarget {
        var account: OffAccount? = null

        override suspend fun contribute(contribution: FoodContribution, account: OffAccount): ContributionOutcome {
            this.account = account
            return ContributionOutcome.Sent
        }
    }

    private companion object {
        val COMPTE = OffAccount(userId = "charly", password = "secret")

        val TAPENADE = Food(
            id = FoodId("f-tapenade"),
            source = FoodSource.CUSTOM,
            sourceRef = "3017620422003",
            name = "Tapenade maison",
            per100g = NutrientValues(kcal = 39.0, protein = 2.18, carbs = 3.5, fat = 0.86, fiber = 3.6),
        )

        val CONTRIBUTION = checkNotNull(FoodContribution.of(TAPENADE))
    }
}
