package app.hexavore.integration.reminders

import androidx.test.core.app.ApplicationProvider
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderLine
import app.hexavore.domain.reminder.ReminderMessage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Chaque ligne a sa phrase et chaque rappel son annonce de pause : une ligne ajoutée sans texte
 * fait échouer ce test, pas une notification le soir. Aucune valeur n'est comparée ici (les
 * textes changent sans que le code ne change).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderTextsTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun `chaque ligne a un titre et un corps`() {
        ReminderLine.entries.forEach { line ->
            val message = ReminderMessage(
                reminder = line.reminder,
                line = line,
                kind = GrowthKind.PLANT,
                streakDays = 3,
                kcalLeft = 400,
            )

            ReminderTexts.title(context, message)
            ReminderTexts.body(context, message)
        }
    }

    @Test
    fun `chaque rappel a une annonce de pause et une phrase publique`() {
        Reminder.entries.forEach { reminder ->
            val pause = ReminderMessage(reminder = reminder, line = null, kind = GrowthKind.PLANT)

            ReminderTexts.title(context, pause)
            ReminderTexts.body(context, pause)
            ReminderTexts.public(context, reminder)
        }
    }
}
