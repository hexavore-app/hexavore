package app.hexavore.integration.reminders

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryReminderJournal
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderLine
import app.hexavore.domain.reminder.ReminderMessage
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Le style d'une notification, pas ses pixels : une image ne se compare pas, elle change sans raison. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderPosterTest {
    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val notifications = application.getSystemService(NotificationManager::class.java)
    private val poster = ReminderPoster(
        context = application,
        look = NotificationLook(
            icon = android.R.drawable.ic_dialog_info,
            color = android.R.color.black,
            stageArt = { _, _ -> android.R.drawable.ic_dialog_info },
        ),
        journal = InMemoryReminderJournal(),
        clock = FixedClock.atNoon(TODAY),
    )

    @Test
    fun `l'etape atteinte montre son dessin`() = runTest {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        poster.post(ReminderMessage(Reminder.STAGE, ReminderLine.STAGE_REACHED, kind = GrowthKind.PLANT, stage = 3))

        assertTrue(styleOfPosted().endsWith("BigPictureStyle"))
    }

    @Test
    fun `un repas n'a que son texte`() = runTest {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        poster.post(ReminderMessage(Reminder.LUNCH, ReminderLine.LUNCH_SENTENCE, kind = GrowthKind.PLANT))

        assertTrue(styleOfPosted().endsWith("BigTextStyle"))
    }

    @Test
    fun `une pause de l'etape ne montre aucun dessin`() = runTest {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        poster.post(ReminderMessage(Reminder.STAGE, line = null, kind = GrowthKind.PLANT))

        assertTrue(styleOfPosted().endsWith("BigTextStyle"))
    }

    private fun styleOfPosted(): String = shadowOf(notifications).allNotifications.single().extras
        .getString(Notification.EXTRA_TEMPLATE).orEmpty()

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 3, 15)
    }
}
