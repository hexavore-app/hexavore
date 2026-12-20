package app.hexavore.domain.usecase

import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryAdjustmentSettings
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.core.testing.InMemoryProfiles
import app.hexavore.core.testing.InMemoryProgressStore
import app.hexavore.core.testing.InMemoryReminderAnnouncements
import app.hexavore.core.testing.InMemoryReminderJournal
import app.hexavore.core.testing.InMemoryReminderSettings
import app.hexavore.core.testing.InMemoryWeightLog
import app.hexavore.domain.diary.Dish
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.diary.EntrySource
import app.hexavore.domain.diary.MealMoment
import app.hexavore.domain.profile.WeightEntry
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderSetup
import app.hexavore.domain.reminder.Ring
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Un rappel ne sonne que s'il a quelque chose à dire, dans les limites du jour, et de moins
 * en moins quand on l'ignore : un rappel inutile finit coupé avec tout le canal.
 */
class ShouldRemindTest {
    private val diary = InMemoryDiaryRepository()
    private val settings = InMemoryReminderSettings()
    private val journal = InMemoryReminderJournal()
    private val weights = InMemoryWeightLog()
    private val clock = FixedClock.atNoon(TODAY)
    private val announcements = InMemoryReminderAnnouncements()
    private val progress = ProgressReminders(
        ObserveProgress(diary, InMemoryGoals(), InMemoryProgressStore(), clock),
        SuggestGoalAdjustment(weights, diary, InMemoryGoals(), InMemoryProfiles(), InMemoryAdjustmentSettings(), clock),
        diary,
        announcements,
        clock,
    )
    private val decide = ShouldRemind(diary, weights, PlanReminders(settings, diary, clock), journal, clock, progress)
    private val matin = FixedClock(TODAY.atTime(8, 15).atZone(PARIS).toInstant())
    private val pesee = ShouldRemind(diary, weights, PlanReminders(settings, diary, matin), journal, matin, progress)

    private suspend fun shouldRemind(reminder: Reminder): Boolean = decide(reminder) == Ring.REMIND

    @Test
    fun `un rappel eteint se tait`() = runTest {
        settings.setEnabled(Reminder.BREAKFAST, enabled = false)

        assertFalse(shouldRemind(Reminder.BREAKFAST))
    }

    @Test
    fun `un repas rien note sonne`() = runTest {
        assertTrue(shouldRemind(Reminder.BREAKFAST))
    }

    @Test
    fun `un repas deja note se tait, et lui seul`() = runTest {
        diary.setContent(listOf(dish(TODAY, at = LocalTime.of(8, 0))))

        assertFalse(shouldRemind(Reminder.BREAKFAST))
        assertTrue(shouldRemind(Reminder.LUNCH), "le petit-dejeuner ne couvre pas le dejeuner")
    }

    @Test
    fun `le moment ecrit sur le plat l'emporte sur son heure`() = runTest {
        // Le moment choisi fait taire le rappel, pas l'heure.
        diary.setContent(listOf(dish(TODAY, at = LocalTime.of(13, 0), moment = MealMoment.BREAKFAST)))

        assertFalse(shouldRemind(Reminder.BREAKFAST))
        assertTrue(shouldRemind(Reminder.LUNCH))
    }

    @Test
    fun `l'heure d'un plat se lit dans le fuseau de l'horloge`() = runTest {
        // Lue dans le fuseau, pas en UTC.
        val loggedAt = Instant.parse("2026-03-15T04:30:00Z")
        diary.setContent(listOf(dish(TODAY, loggedAt = loggedAt)))

        assertFalse(shouldRemind(Reminder.BREAKFAST))
        assertTrue(shouldRemind(Reminder.DINNER))
    }

    @Test
    fun `un plat d'un autre jour ne fait taire personne`() = runTest {
        diary.setContent(listOf(dish(TODAY.minusDays(1), at = LocalTime.of(8, 0))))

        assertTrue(shouldRemind(Reminder.BREAKFAST))
    }

    @Test
    fun `la serie sonne quand elle court et que la journee est vide`() = runTest {
        diary.setContent(listOf(dish(TODAY.minusDays(2)), dish(TODAY.minusDays(1))))

        assertTrue(shouldRemind(Reminder.STREAK))
    }

    @Test
    fun `la serie se tait quand la journee est notee`() = runTest {
        diary.setContent(listOf(dish(TODAY.minusDays(1)), dish(TODAY)))

        assertFalse(shouldRemind(Reminder.STREAK))
    }

    @Test
    fun `la serie se tait quand rien n'a commence`() = runTest {
        assertFalse(shouldRemind(Reminder.STREAK))
    }

    @Test
    fun `la serie se tait quand hier l'a deja cassee`() = runTest {
        // La serie est deja perdue.
        diary.setContent(listOf(dish(TODAY.minusDays(3)), dish(TODAY.minusDays(2))))

        assertFalse(shouldRemind(Reminder.STREAK))
    }

    @Test
    fun `la serie sonne quand un joker a tenu hier`() = runTest {
        // Sept jours notes, puis hier vide : le joker l'a gele, la serie court encore.
        diary.setContent((2L..8L).map { dish(TODAY.minusDays(it)) })

        assertTrue(shouldRemind(Reminder.STREAK))
    }

    @Test
    fun `la serie eteinte se tait meme quand elle court`() = runTest {
        diary.setContent(listOf(dish(TODAY.minusDays(1))))
        settings.setEnabled(Reminder.STREAK, enabled = false)

        assertFalse(shouldRemind(Reminder.STREAK))
    }

    @Test
    fun `seul le reglage du rappel compte, pas celui des autres`() = runTest {
        val reglages = InMemoryReminderSettings(ReminderSetup(enabled = setOf(Reminder.DINNER)))
        val seul = ShouldRemind(diary, weights, PlanReminders(reglages, diary, clock), journal, clock, progress)

        assertEquals(Ring.REMIND, seul(Reminder.DINNER))
        assertEquals(Ring.SILENT, seul(Reminder.LUNCH))
    }

    @Test
    fun `trois rappels dans la journee suffisent`() = runTest {
        listOf(1L, 5L, 9L).forEach { journal.posted(Reminder.BREAKFAST, TODAY.atHour(0).plusSeconds(it * 3600)) }
        clock.instant = TODAY.atHour(13)

        assertFalse(shouldRemind(Reminder.LUNCH))
    }

    @Test
    fun `jamais deux rappels a moins de trois heures`() = runTest {
        journal.posted(Reminder.BREAKFAST, TODAY.atHour(10))

        assertFalse(shouldRemind(Reminder.LUNCH))
        clock.instant = TODAY.atHour(13)
        assertTrue(shouldRemind(Reminder.LUNCH))
    }

    @Test
    fun `rien la nuit, sauf a une heure reglee a la main`() = runTest {
        clock.instant = TODAY.atHour(7)
        assertFalse(shouldRemind(Reminder.BREAKFAST))

        settings.setTime(Reminder.BREAKFAST, LocalTime.of(7, 0))
        assertTrue(shouldRemind(Reminder.BREAKFAST))
    }

    @Test
    fun `un soir vide, le diner laisse la place a la serie`() = runTest {
        diary.setContent(listOf(dish(TODAY.minusDays(1))))
        clock.instant = TODAY.atHour(19).plusSeconds(30 * 60)

        assertFalse(shouldRemind(Reminder.DINNER))
        clock.instant = TODAY.atHour(21)
        assertTrue(shouldRemind(Reminder.STREAK))
    }

    @Test
    fun `sans serie a sauver, le diner sonne`() = runTest {
        clock.instant = TODAY.atHour(19).plusSeconds(30 * 60)

        assertTrue(shouldRemind(Reminder.DINNER))
    }

    @Test
    fun `ignore trois jours de suite, il ne sonne plus qu'un jour sur deux`() = runTest {
        ignoredDays(Reminder.LUNCH, 3L, 2L, 1L)

        assertEquals(Ring.SILENT, decide(Reminder.LUNCH), "il a sonne hier")
        clock.instant = TODAY.plusDays(1).atHour(12)
        assertEquals(Ring.REMIND, decide(Reminder.LUNCH))
    }

    @Test
    fun `ignore sept fois, il annonce sa pause une fois puis se tait`() = runTest {
        ignoredDays(Reminder.LUNCH, 15L, 14L, 13L, 11L, 9L, 7L, 5L)

        assertEquals(Ring.PAUSE, decide(Reminder.LUNCH))
        journal.posted(Reminder.LUNCH, clock.now())
        clock.instant = TODAY.plusDays(4).atHour(12)
        assertEquals(Ring.SILENT, decide(Reminder.LUNCH))
    }

    @Test
    fun `un dejeuner note le reveille`() = runTest {
        ignoredDays(Reminder.LUNCH, 16L, 15L, 14L, 12L, 10L, 8L, 6L, 4L)
        diary.setContent(listOf(dish(TODAY.minusDays(2), at = LocalTime.of(12, 40))))

        assertEquals(Ring.REMIND, decide(Reminder.LUNCH))
    }

    @Test
    fun `un rappel touche n'est pas ignore`() = runTest {
        ignoredDays(Reminder.LUNCH, 4L, 3L, 2L)
        journal.opened(Reminder.LUNCH)

        assertEquals(Ring.REMIND, decide(Reminder.LUNCH))
    }

    @Test
    fun `la pesee et le retour restent eteints tant qu'on ne les allume pas`() = runTest {
        weights.record(WeightEntry(TODAY.minusDays(8), 80.0))
        diary.setContent(listOf(dish(TODAY.minusDays(4), at = LocalTime.of(12, 40))))

        assertEquals(Ring.SILENT, pesee(Reminder.WEIGHING))
        assertEquals(Ring.SILENT, decide(Reminder.RETURN))
    }

    @Test
    fun `la pesee ne sonne jamais avant sa premiere pesee`() = runTest {
        settings.setEnabled(Reminder.WEIGHING, enabled = true)

        assertEquals(Ring.SILENT, pesee(Reminder.WEIGHING))
    }

    @Test
    fun `la pesee ne sonne pas avant sept jours depuis la derniere`() = runTest {
        settings.setEnabled(Reminder.WEIGHING, enabled = true)
        weights.record(WeightEntry(TODAY.minusDays(6), 80.0))

        assertEquals(Ring.SILENT, pesee(Reminder.WEIGHING))
    }

    @Test
    fun `la pesee sonne sept jours apres la derniere, a son heure du matin`() = runTest {
        settings.setEnabled(Reminder.WEIGHING, enabled = true)
        weights.record(WeightEntry(TODAY.minusDays(7), 80.0))

        assertEquals(Ring.REMIND, pesee(Reminder.WEIGHING))
    }

    @Test
    fun `une pesee demandee et ignoree ne revient pas tant qu'aucune pesee plus recente n'arrive`() = runTest {
        settings.setEnabled(Reminder.WEIGHING, enabled = true)
        weights.record(WeightEntry(TODAY.minusDays(9), 80.0))
        journal.posted(Reminder.WEIGHING, TODAY.minusDays(2).atHour(8))

        assertEquals(Ring.SILENT, pesee(Reminder.WEIGHING))
    }

    @Test
    fun `une demande faite avant la derniere pesee ne bloque pas la suivante`() = runTest {
        settings.setEnabled(Reminder.WEIGHING, enabled = true)
        weights.record(WeightEntry(TODAY.minusDays(9), 80.0))
        journal.posted(Reminder.WEIGHING, TODAY.minusDays(10).atHour(8))

        assertEquals(Ring.REMIND, pesee(Reminder.WEIGHING))
    }

    @Test
    fun `le retour ne sonne qu'au troisieme et au septieme jour sans repas`() = runTest {
        settings.setEnabled(Reminder.RETURN, enabled = true)
        assertFalse(shouldRemind(Reminder.RETURN), "jamais de repas note : rien a rappeler")

        diary.setContent(listOf(dish(TODAY.minusDays(3), at = LocalTime.of(12, 40))))
        assertFalse(shouldRemind(Reminder.RETURN), "deux jours sans repas : pas encore")

        diary.setContent(listOf(dish(TODAY.minusDays(4), at = LocalTime.of(12, 40))))
        assertTrue(shouldRemind(Reminder.RETURN), "trois jours sans repas : le retour sonne")

        diary.setContent(listOf(dish(TODAY.minusDays(5), at = LocalTime.of(12, 40))))
        assertFalse(shouldRemind(Reminder.RETURN), "quatre jours : entre les deux, rien")

        diary.setContent(listOf(dish(TODAY.minusDays(8), at = LocalTime.of(12, 40))))
        assertTrue(shouldRemind(Reminder.RETURN), "une semaine sans repas : le second retour")
    }

    @Test
    fun `le retour se tait des qu'un repas est note aujourd'hui`() = runTest {
        settings.setEnabled(Reminder.RETURN, enabled = true)
        diary.setContent(listOf(dish(TODAY.minusDays(4), at = LocalTime.of(12, 40))))
        assertTrue(shouldRemind(Reminder.RETURN), "precondition : trois jours sans repas")

        diary.setContent(
            listOf(
                dish(TODAY.minusDays(4), at = LocalTime.of(12, 40)),
                dish(TODAY, at = LocalTime.of(8, 0)),
            ),
        )
        assertFalse(shouldRemind(Reminder.RETURN), "un petit-dejeuner note ce matin reprend le fil")
    }

    /** Ce rappel a sonne ces jours-la a midi, sans reponse. */
    private suspend fun ignoredDays(reminder: Reminder, vararg daysAgo: Long) =
        daysAgo.forEach { journal.posted(reminder, TODAY.minusDays(it).atHour(12)) }

    private fun LocalDate.atHour(hour: Int): Instant = atTime(hour, 0).atZone(PARIS).toInstant()

    private fun dish(
        date: LocalDate,
        at: LocalTime = LocalTime.of(12, 0),
        loggedAt: Instant = FixedClock.atNoon(date).instant.atZone(PARIS).with(at).toInstant(),
        moment: MealMoment? = null,
    ): Dish = Dish(
        id = DishId("$date-$at-$loggedAt"),
        date = date,
        source = EntrySource.MANUAL,
        loggedAt = loggedAt,
        entries = emptyList(),
        moment = moment,
    )

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 3, 15)
        val PARIS: ZoneId = ZoneId.of("Europe/Paris")
    }
}
