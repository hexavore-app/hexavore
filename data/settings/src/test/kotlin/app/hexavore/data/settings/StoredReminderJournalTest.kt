package app.hexavore.data.settings

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import app.hexavore.core.testing.TestDispatchers
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderJournal
import app.hexavore.domain.reminder.ReminderPost
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

/** Le contrat sur de vraies préférences, et ce qu'elles seules peuvent contenir. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class StoredReminderJournalTest : ReminderJournalContract() {
    override fun journal(): ReminderJournal =
        StoredReminderJournal(preferences, TestDispatchers(UnconfinedTestDispatcher()))

    @Test
    fun `une ligne illisible ou un rappel inconnu se lisent comme absents, une phrase inconnue comme aucune`() =
        runBlocking {
            preferences.edit {
                putString("reminder.journal", "LUNCH|1773572400000|0|GOUTER\nSNACK|1|0\nDINNER|abc|0\n\nSTREAK")
            }

            assertEquals(listOf(ReminderPost(Reminder.LUNCH, Instant.ofEpochMilli(1773572400000))), journal().posts())
        }

    private val preferences by lazy {
        ApplicationProvider
            .getApplicationContext<Context>()
            .getSharedPreferences("reminder_journal_test", Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() }
    }
}
