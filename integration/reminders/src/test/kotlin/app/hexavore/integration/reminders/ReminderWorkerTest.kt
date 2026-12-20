package app.hexavore.integration.reminders

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryAdjustmentSettings
import app.hexavore.core.testing.InMemoryAiCredentials
import app.hexavore.core.testing.InMemoryAppearanceSettings
import app.hexavore.core.testing.InMemoryDiaryRepository
import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.core.testing.InMemoryProfiles
import app.hexavore.core.testing.InMemoryProgressStore
import app.hexavore.core.testing.InMemoryReminderAnnouncements
import app.hexavore.core.testing.InMemoryReminderJournal
import app.hexavore.core.testing.InMemoryReminderSettings
import app.hexavore.core.testing.InMemoryWeightLog
import app.hexavore.core.testing.SampleDiary
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.ApiKey
import app.hexavore.domain.ai.ProviderCredentials
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderScheduler
import app.hexavore.domain.usecase.ComposeReminder
import app.hexavore.domain.usecase.GetDaySummary
import app.hexavore.domain.usecase.ObserveGrowthKind
import app.hexavore.domain.usecase.ObserveProgress
import app.hexavore.domain.usecase.PlanReminders
import app.hexavore.domain.usecase.ProgressReminders
import app.hexavore.domain.usecase.RescheduleReminders
import app.hexavore.domain.usecase.ShouldRemind
import app.hexavore.domain.usecase.SuggestGoalAdjustment
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime

/** Le travail replanifie toujours, et ne notifie que s'il a à dire. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderWorkerTest {
    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val notifications = application.getSystemService(NotificationManager::class.java)
    private val diary = InMemoryDiaryRepository()
    private val weights = InMemoryWeightLog()
    private val settings = InMemoryReminderSettings()
    private val planned = mutableListOf<Map<Reminder, LocalTime>>()
    private val journal = InMemoryReminderJournal()
    private val clock = FixedClock.atNoon(TODAY)
    private val plans = PlanReminders(settings, diary, clock)
    private val announcements = InMemoryReminderAnnouncements()
    private val observeProgress = ObserveProgress(diary, InMemoryGoals(), InMemoryProgressStore(), clock)
    private val progress = ProgressReminders(
        observeProgress,
        SuggestGoalAdjustment(weights, diary, InMemoryGoals(), InMemoryProfiles(), InMemoryAdjustmentSettings(), clock),
        diary,
        announcements,
        clock,
    )
    private val credentials = InMemoryAiCredentials()

    @Test
    fun `un rappel qui a a dire notifie, et replanifie`() = runTest {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        assertEquals(ListenableWorker.Result.success(), run(Reminder.LUNCH))

        assertEquals(1, planned.size)
        val posted = shadowOf(notifications).allNotifications
        assertEquals(1, posted.size)
        assertEquals("hexavore.meals", posted.single().channelId)
        assertTrue("les canaux existent", notifications.getNotificationChannel("hexavore.streak") != null)
        assertEquals(listOf(Reminder.LUNCH), journal.posts().map { it.reminder })
    }

    @Test
    fun `les boutons suivent ce qui est vrai, l'ecran verrouille ne voit rien de personnel`() = runTest {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        diary.setContent(SampleDiary.day(TODAY.minusDays(1)))
        withLauncher()

        run(Reminder.LUNCH)
        val sans = shadowOf(notifications).allNotifications.single()
        assertEquals(2, sans.actions.size)
        assertEquals(Notification.VISIBILITY_PRIVATE, sans.visibility)
        assertTrue(sans.publicVersion != null)
        val again = ReminderIntents.touched(shadowOf(sans.actions.last().actionIntent).savedIntent)
        assertEquals(ReminderTap(Reminder.LUNCH, ReminderAction.AGAIN, DishId("sample-13")), again)

        credentials.save(AiProvider.ANTHROPIC, ProviderCredentials(ApiKey("sk-ant-test"), "modele", "https://x/"))
        clock.instant = clock.instant.plusSeconds(4 * 3600L)
        run(Reminder.LUNCH)
        assertEquals("Noter, Photo, Comme hier", 3, shadowOf(notifications).allNotifications.single().actions.size)
    }

    @Test
    fun `l'ancien canal unique disparait`() = runTest {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notifications.createNotificationChannel(
            NotificationChannel("hexavore.reminders", "ancien", NotificationManager.IMPORTANCE_DEFAULT),
        )

        run(Reminder.LUNCH)

        assertEquals(null, notifications.getNotificationChannel("hexavore.reminders"))
    }

    @Test
    fun `ignore sept fois, il annonce sa pause dans son canal`() = runTest {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        listOf(15L, 14L, 13L, 11L, 9L, 7L, 5L).forEach {
            journal.posted(Reminder.LUNCH, clock.now().minusSeconds(it * DAY))
        }

        run(Reminder.LUNCH)

        val pause = shadowOf(notifications).allNotifications.single()
        assertEquals("une pause n'a pas de bouton", null, pause.actions)
        assertEquals(8, journal.posts().size)
        assertEquals(null, journal.posts().last().line)
    }

    @Test
    fun `une notification touchee dit quel rappel l'a ouverte`() = runTest {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        withLauncher()

        run(Reminder.DINNER)

        val intent = shadowOf(shadowOf(notifications).allNotifications.single().contentIntent).savedIntent
        assertEquals(ReminderTap(Reminder.DINNER, ReminderAction.OPEN), ReminderIntents.touched(intent))
        assertEquals(null, ReminderIntents.touched(Intent()))
    }

    @Test
    fun `un repas deja note se tait, mais le suivant se pose`() = runTest {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        diary.setContent(SampleDiary.day(TODAY))

        run(Reminder.BREAKFAST)

        assertEquals(1, planned.size)
        assertEquals(0, shadowOf(notifications).allNotifications.size)
    }

    @Test
    fun `sans la permission, rien ne s'affiche`() = runTest {
        shadowOf(application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        run(Reminder.LUNCH)

        assertEquals(1, planned.size)
        assertEquals(0, shadowOf(notifications).allNotifications.size)
        assertEquals("rien n'est parti, rien n'est ecrit", emptyList<Any>(), journal.posts())
    }

    @Test
    fun `un travail sans rappel connu ne fait rien et reussit`() = runTest {
        // Un nom d'une ancienne version : ni chute ni nouvel essai sans fin.
        assertEquals(ListenableWorker.Result.success(), run(name = "GOUTER"))

        assertEquals(0, planned.size)
    }

    /** Ce module n'a pas d'activité : un lanceur pour le test, sans quoi aucune intention. */
    private fun withLauncher() {
        val launcher = ComponentName(application, "app.hexavore.Lanceur")
        shadowOf(application.packageManager).apply {
            addActivityIfNotPresent(launcher)
            addIntentFilterForActivity(
                launcher,
                IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) },
            )
        }
    }

    private suspend fun run(reminder: Reminder? = null, name: String? = reminder?.name): ListenableWorker.Result =
        TestListenableWorkerBuilder<ReminderWorker>(application)
            .setInputData(name?.let { workDataOf(ReminderWorker.KEY_REMINDER to it) } ?: workDataOf())
            .setWorkerFactory(factory)
            .build()
            .doWork()

    private val factory = object : WorkerFactory() {
        override fun createWorker(context: Context, workerClassName: String, parameters: WorkerParameters) =
            ReminderWorker(
                context = context,
                parameters = parameters,
                shouldRemind = ShouldRemind(diary, weights, plans, journal, clock, progress),
                compose = ComposeReminder(
                    GetDaySummary(diary, InMemoryGoals(), clock),
                    diary,
                    credentials,
                    ObserveGrowthKind(InMemoryAppearanceSettings()),
                    journal,
                    clock,
                    observeProgress,
                ),
                reschedule = RescheduleReminders(
                    plans,
                    object : ReminderScheduler {
                        override suspend fun reschedule(schedule: Map<Reminder, LocalTime>) {
                            planned += schedule
                        }
                    },
                ),
                poster = ReminderPoster(
                    context = context,
                    look = NotificationLook(
                        icon = android.R.drawable.ic_dialog_info,
                        color = android.R.color.black,
                        stageArt = { _, _ -> android.R.drawable.ic_dialog_info },
                    ),
                    journal = journal,
                    clock = clock,
                ),
                progress = progress,
            )
    }

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 3, 15)
        const val DAY = 24 * 3600L
    }
}
