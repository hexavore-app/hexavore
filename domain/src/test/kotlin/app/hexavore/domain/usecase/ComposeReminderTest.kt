package app.hexavore.domain.usecase

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryAiCredentials
import app.hexavore.core.testing.InMemoryAppearanceSettings
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.core.testing.InMemoryProgressStore
import app.hexavore.core.testing.InMemoryReminderJournal
import app.hexavore.core.testing.SampleDiary
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.ApiKey
import app.hexavore.domain.ai.ProviderCredentials
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.reminder.AgainDish
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderLine
import app.hexavore.domain.reminder.Ring
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** Un rappel parle de ce qui est vrai aujourd'hui, et ne répète pas sa dernière phrase. */
class ComposeReminderTest {
    private val diary = InMemoryDiaryRepository()
    private val goals = InMemoryGoals()
    private val credentials = InMemoryAiCredentials()
    private val appearance = InMemoryAppearanceSettings()
    private val journal = InMemoryReminderJournal()
    private val clock = FixedClock.atNoon(TODAY)

    // Une progression a besoin d'un objectif : sans lui, l'etape reste a zero.
    private val observeProgress = ObserveProgress(
        diary,
        InMemoryGoals(listOf(progressGoal(TODAY))),
        InMemoryProgressStore(),
        clock,
    )
    private val compose = ComposeReminder(
        GetDaySummary(diary, goals, clock),
        diary,
        credentials,
        ObserveGrowthKind(appearance),
        journal,
        clock,
        observeProgress,
    )

    @Test
    fun `sans rien a citer, la premiere phrase simple, sans bouton en plus`() = runTest {
        val message = compose(Reminder.LUNCH, Ring.REMIND)

        assertEquals(ReminderLine.LUNCH_SENTENCE, message.line)
        assertNull(message.again)
        assertNull(message.kcalLeft)
        assertFalse(message.photo)
        assertEquals(GrowthKind.PLANT, message.kind)
    }

    @Test
    fun `l'etape atteinte porte son numero, les autres rappels n'en montrent aucun`() = runTest {
        diary.setContent(loggedEveryDay(TODAY.minusDays(60), TODAY.minusDays(1)))

        val stage = compose(Reminder.STAGE, Ring.REMIND).stage

        assertTrue(stage > 0, "precondition : une etape franchie")
        assertEquals(observeProgress().first().stage, stage)
        assertEquals(0, compose(Reminder.LUNCH, Ring.REMIND).stage)
    }

    @Test
    fun `une phrase dite n'est pas redite tant qu'une autre peut parler`() = runTest {
        journal.posted(Reminder.LUNCH, clock.now().minusSeconds(DAY), ReminderLine.LUNCH_SENTENCE)

        val line = compose(Reminder.LUNCH, Ring.REMIND).line
        assertNotEquals(ReminderLine.LUNCH_SENTENCE, line)
        assertEquals(ReminderLine.LUNCH_GROW, line, "les autres demandent ce qui manque")
    }

    @Test
    fun `le plat d'hier au meme moment se propose, avec son nom`() = runTest {
        diary.setContent(SampleDiary.day(TODAY.minusDays(1)))

        val message = compose(Reminder.BREAKFAST, Ring.REMIND)

        assertEquals(AgainDish(DishId("sample-8"), "Pain complet, Yaourt nature"), message.again)
        val lunch = compose(Reminder.LUNCH, Ring.REMIND).again
        assertEquals("Riz blanc cuit, Filet de poulet…", lunch?.name)
    }

    @Test
    fun `les calories restantes se citent, jamais un depassement`() = runTest {
        goals.replace(InMemoryGoals.maintenance(TODAY.minusDays(30)))
        assertEquals(2000, compose(Reminder.DINNER, Ring.REMIND).kcalLeft)
        assertNull(compose(Reminder.STREAK, Ring.REMIND).kcalLeft, "la serie ne parle pas de calories")

        diary.setContent(
            List(4) {
                SampleDiary.day(TODAY)
            }.flatten().mapIndexed { i, dish -> dish.copy(id = DishId("$i")) },
        )
        val over = compose(Reminder.DINNER, Ring.REMIND)
        assertNull(over.kcalLeft)
        assertTrue(over.line?.needs != ReminderLine.Need.KCAL_LEFT)
    }

    @Test
    fun `la serie dit ses jours, le bouton photo suit la cle, le cristal parle aussi`() = runTest {
        diary.setContent((1L..5L).map { SampleDiary.day(TODAY.minusDays(it)).first().copy(id = DishId("$it")) })
        credentials.save(AiProvider.ANTHROPIC, ProviderCredentials(ApiKey("sk-ant-test"), "modele", "https://x/"))
        appearance.setGrowthKind(GrowthKind.CRYSTAL)

        val message = compose(Reminder.STREAK, Ring.REMIND)

        assertEquals(5, message.streakDays)
        assertTrue(message.photo)
        assertEquals(GrowthKind.CRYSTAL, message.kind)
    }

    @Test
    fun `le retour dit le troisieme jour, puis la semaine, selon les jours sans repas`() = runTest {
        diary.setContent(SampleDiary.day(TODAY.minusDays(4)))
        assertEquals(ReminderLine.RETURN_THREE, compose(Reminder.RETURN, Ring.REMIND).line)

        diary.setContent(SampleDiary.day(TODAY.minusDays(8)))
        assertEquals(ReminderLine.RETURN_WEEK, compose(Reminder.RETURN, Ring.REMIND).line)
    }

    @Test
    fun `la pesee a sa phrase, sans chiffre ni bouton`() = runTest {
        val message = compose(Reminder.WEIGHING, Ring.REMIND)

        assertEquals(ReminderLine.WEIGHING_ASK, message.line)
        assertNull(message.again)
        assertNull(message.kcalLeft)
    }

    @Test
    fun `l'annonce de pause n'a ni phrase ni bouton`() = runTest {
        diary.setContent(SampleDiary.day(TODAY.minusDays(1)))

        val message = compose(Reminder.BREAKFAST, Ring.PAUSE)

        assertNull(message.line)
        assertNull(message.again)
    }

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 3, 15)
        const val DAY = 24 * 3600L
    }
}
