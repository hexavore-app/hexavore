package app.hexavore.data.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hexavore.core.testing.TestDispatchers
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.ApiKey
import app.hexavore.domain.ai.ProviderCredentials
import app.hexavore.domain.food.OffAccount
import app.hexavore.domain.notice.Notice
import app.hexavore.domain.opening.OpeningRecord
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/**
 * « Effacer toutes mes données » sur de vraies `SharedPreferences` : plus rien sur le
 * disque, et plus rien dans les flux.
 */
@RunWith(RobolectricTestRunner::class)
class ErasablePreferencesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val dispatchers = TestDispatchers(UnconfinedTestDispatcher())

    private val aiFile = context.getSharedPreferences("erase-ai", Context.MODE_PRIVATE)
    private val adjustmentFile = context.getSharedPreferences("erase-adjustment", Context.MODE_PRIVATE)
    private val contributionFile = context.getSharedPreferences("erase-contribution", Context.MODE_PRIVATE)

    // Un faux chiffrement : on juge ce qui reste dans les fichiers.
    private val cipher = object : SecretCipher {
        override fun encrypt(plain: String): String = plain.reversed()

        override fun decrypt(encoded: String): String? = encoded.reversed()
    }
    private val deep = StoredDeepAnalysisSettings(aiFile, dispatchers)
    private val credentials = StoredAiCredentials(aiFile, cipher, dispatchers)
    private val contribution = StoredContributionSettings(contributionFile, cipher, dispatchers)
    private val adjustment = StoredAdjustmentSettings(adjustmentFile, dispatchers)
    private val noticeFile = context.getSharedPreferences("erase-notices", Context.MODE_PRIVATE)
    private val notices = StoredNoticeSettings(noticeFile, dispatchers)
    private val consent = StoredPhotoConsent(aiFile, dispatchers)

    // Les rappels partagent le fichier des pastilles.
    private val reminders = StoredReminderSettings(noticeFile, dispatchers)

    // Le registre des ouvertures aussi, et pour la meme raison.
    private val openings = StoredOpeningLedger(noticeFile, dispatchers)

    private val erasable = ErasablePreferences(
        stores = FlowBackedStores(credentials, contribution, adjustment, notices, deep, reminders, openings),
        files = listOf(aiFile, adjustmentFile, contributionFile, noticeFile),
        dispatchers = dispatchers,
    )

    @Test
    fun `la cle d API ne revient pas`() = runTest {
        credentials.save(AiProvider.ANTHROPIC, CLE)

        erasable.erase()

        assertNull(credentials.observe().first().credentials[AiProvider.ANTHROPIC])
    }

    @Test
    fun `le compte Open Food Facts ne revient pas`() = runTest {
        contribution.save(OffAccount("charly", "secret"))

        erasable.erase()

        assertNull(contribution.observe().first().account)
    }

    @Test
    fun `l etat de l adaptation ne revient pas`() = runTest {
        // « Ne plus proposer » ne survit pas.
        adjustment.stop()
        adjustment.accepted(LUNDI)

        erasable.erase()

        val setup = adjustment.observe().first()
        assertTrue("une installation neuve a l'adaptation active", setup.enabled)
        assertNull(setup.lastAcceptedOn)
    }

    @Test
    fun `le consentement photo ne revient pas`() = runTest {
        // Le consentement photo non plus.
        consent.accept()

        erasable.erase()

        assertEquals(false, consent.accepted())
    }

    @Test
    fun `les astuces se rallument et le registre des ouvertures repart a zero`() = runTest {
        // Les astuces et la demande d'avis repartent du debut.
        openings.setEnabled(false)
        openings.write(OpeningRecord(openings = 12, ratingClosed = true))

        erasable.erase()

        assertEquals(true, openings.observe().first())
        assertEquals(OpeningRecord(), openings.read())
    }

    @Test
    fun `les reglages de pastilles reviennent a leur etat neuf`() = runTest {
        // Une pastille eteinte se rallume.
        notices.setEnabled(Notice.WEIGHT_STALE, enabled = false)

        erasable.erase()

        assertTrue("toutes les pastilles se rallument", Notice.WEIGHT_STALE in notices.observe().first())
    }

    @Test
    fun `l analyse approfondie repart decochee`() = runTest {
        // L'analyse approfondie aussi.
        deep.setEnabled(enabled = true)

        erasable.erase()

        assertEquals(false, deep.enabled())
    }

    @Test
    fun `aucun fichier ne garde quoi que ce soit`() = runTest {
        // Ce que personne n'a modelise part aussi : les cles sont ecrites a la main.
        aiFile.edit().putString("un_reglage_futur", "valeur").commit()
        adjustmentFile.edit().putInt("un_compteur", 12).commit()
        contributionFile.edit().putBoolean("un_drapeau", true).commit()
        noticeFile.edit().putString("un_reglage", "x").commit()

        erasable.erase()

        listOf(aiFile, adjustmentFile, contributionFile, noticeFile).forEach { fichier ->
            assertTrue("il reste ${fichier.all}", fichier.all.isEmpty())
        }
    }

    @Test
    fun `effacer deux fois ne casse rien`() = runTest {
        // Effacer deux fois ne leve pas.
        credentials.save(AiProvider.ANTHROPIC, CLE)

        erasable.erase()
        erasable.erase()

        assertNull(credentials.observe().first().credentials[AiProvider.ANTHROPIC])
    }

    private companion object {
        val CLE = ProviderCredentials(
            apiKey = ApiKey("sk-ant-de-test"),
            model = "claude-opus-5",
            baseUrl = "https://exemple.test/",
        )
        val LUNDI: LocalDate = LocalDate.of(2026, 8, 17)
    }
}
