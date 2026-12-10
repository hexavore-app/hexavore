package app.hexavore.domain.usecase

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryAiCredentials
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryKeyRejection
import app.hexavore.core.testing.InMemoryNoticeSettings
import app.hexavore.core.testing.InMemoryWeightLog
import app.hexavore.core.testing.SampleDiary
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.ApiKey
import app.hexavore.domain.ai.ProviderCredentials
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.notice.Notice
import app.hexavore.domain.profile.WeightEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * Ce qui mérite une pastille. Chaque règle a deux cas, l'allumage et l'extinction : une
 * pastille perpétuelle est du papier peint.
 */
class ObserveNoticesTest {
    private val settings = InMemoryNoticeSettings()
    private val credentials = InMemoryAiCredentials()
    private val rejection = InMemoryKeyRejection()
    private val weights = InMemoryWeightLog()
    private val diary = InMemoryDiaryRepository()

    // --- Aucune IA ---------------------------------------------------------------------

    @Test
    fun `sans fournisseur actif, la pastille d IA s allume`() = runTest {
        assertTrue(Notice.AI_NOT_CONFIGURED in notices())
    }

    @Test
    fun `une cle enregistree eteint la pastille d IA`() = runTest {
        credentials.save(AiProvider.ANTHROPIC, CLE)

        assertFalse(Notice.AI_NOT_CONFIGURED in notices())
    }

    // --- Cle refusee -------------------------------------------------------------------

    @Test
    fun `une cle refusee s allume, une fois qu il y a une cle`() = runTest {
        credentials.save(AiProvider.ANTHROPIC, CLE)
        rejection.note()

        assertTrue(Notice.AI_KEY_REJECTED in notices())
    }

    @Test
    fun `une cle refusee sans fournisseur actif ne dit rien de plus`() = runTest {
        // Une seule pastille d'IA a la fois.
        rejection.note()

        assertFalse(Notice.AI_KEY_REJECTED in notices())
    }

    @Test
    fun `une analyse qui aboutit eteint la pastille de refus`() = runTest {
        credentials.save(AiProvider.ANTHROPIC, CLE)
        rejection.note()

        rejection.clear()

        assertFalse(Notice.AI_KEY_REJECTED in notices())
    }

    // --- Poids -------------------------------------------------------------------------

    @Test
    fun `sans aucune pesee, la pastille du poids s allume`() = runTest {
        // Aucune pesee compte comme une pesee trop vieille.
        assertTrue(Notice.WEIGHT_STALE in notices())
    }

    @Test
    fun `une pesee du jour eteint la pastille du poids`() = runTest {
        weights.record(WeightEntry(date = AUJOURD_HUI, weightKg = 70.0))

        assertFalse(Notice.WEIGHT_STALE in notices())
    }

    @Test
    fun `une pesee de six jours ne reclame rien`() = runTest {
        // Pas avant la fenetre de sept jours.
        weights.record(WeightEntry(date = AUJOURD_HUI.minusDays(6), weightKg = 70.0))

        assertFalse(Notice.WEIGHT_STALE in notices())
    }

    @Test
    fun `une pesee de sept jours reclame la suivante`() = runTest {
        weights.record(WeightEntry(date = AUJOURD_HUI.minusDays(7), weightKg = 70.0))

        assertTrue(Notice.WEIGHT_STALE in notices())
    }

    // --- Hier --------------------------------------------------------------------------

    @Test
    fun `une veille vide s allume quand l avant-veille etait notee`() = runTest {
        // Un trou : quelqu'un tenait son journal, et hier manque.
        noter(AVANT_HIER)

        assertTrue(Notice.YESTERDAY_EMPTY in notices())
    }

    @Test
    fun `deux journees vides ne s allument pas`() = runTest {
        // L'avant-veille vide : quelqu'un qui ne note pas, pas un oubli.
        assertFalse(Notice.YESTERDAY_EMPTY in notices())
    }

    @Test
    fun `une installation neuve ne reclame rien`() = runTest {
        // Un journal vide n'allume rien.
        assertFalse(Notice.YESTERDAY_EMPTY in notices(), "rien a rattraper quand rien n'a jamais ete note")
    }

    @Test
    fun `une veille notee ne s allume pas`() = runTest {
        noter(AVANT_HIER)
        noter(HIER)

        assertFalse(Notice.YESTERDAY_EMPTY in notices())
    }

    @Test
    fun `c est bien la veille qui est regardee, pas aujourd hui`() = runTest {
        // Le jour courant ne compte pas.
        noter(AVANT_HIER)
        noter(AUJOURD_HUI)

        assertTrue(Notice.YESTERDAY_EMPTY in notices(), "aujourd'hui n'est pas hier")
    }

    // --- Les reglages ------------------------------------------------------------------

    @Test
    fun `une pastille eteinte ne s allume pas, meme quand sa situation est vraie`() = runTest {
        noter(AVANT_HIER)
        settings.setEnabled(Notice.WEIGHT_STALE, enabled = false)

        assertFalse(Notice.WEIGHT_STALE in notices())
        assertTrue(Notice.YESTERDAY_EMPTY in notices(), "les autres ne s'eteignent pas avec elle")
    }

    @Test
    fun `tout eteindre ne laisse rien`() = runTest {
        Notice.entries.forEach { settings.setEnabled(it, enabled = false) }

        assertEquals(emptySet<Notice>(), notices())
    }

    private suspend fun notices() = ObserveNotices(
        settings = settings,
        credentials = credentials,
        rejection = rejection,
        weights = weights,
        diary = diary,
        clock = FixedClock.atNoon(AUJOURD_HUI),
    )().first()

    /**
     * Une journee de demonstration avec ses propres identifiants : `SampleDiary` numerote
     * par l'heure et ecraserait la premiere.
     */
    private suspend fun noter(date: LocalDate) {
        SampleDiary.day(date).forEach { diary.save(it.copy(id = DishId("$date-${it.id.value}"))) }
    }

    private companion object {
        val AUJOURD_HUI: LocalDate = LocalDate.of(2026, 8, 24)
        val HIER: LocalDate = AUJOURD_HUI.minusDays(1)
        val AVANT_HIER: LocalDate = AUJOURD_HUI.minusDays(2)
        val CLE = ProviderCredentials(ApiKey("sk-ant-de-test"), model = "claude-opus-5", baseUrl = "https://x/")
    }
}
