package app.hexavore.data.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hexavore.core.testing.TestDispatchers
import app.hexavore.domain.goal.AdjustmentSetup
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/**
 * Les réponses aux suggestions sur de vraies préférences : ce qu'on écrit se relit, une
 * valeur illisible ne devient pas une réponse.
 */
@RunWith(RobolectricTestRunner::class)
class StoredAdjustmentSettingsTest {
    private val preferences = ApplicationProvider
        .getApplicationContext<Context>()
        .getSharedPreferences("adjustment-test", Context.MODE_PRIVATE)

    private val settings = StoredAdjustmentSettings(preferences, TestDispatchers(UnconfinedTestDispatcher()))

    @Test
    fun `sans rien, l adaptation est active et n a jamais repondu`() = runTest {
        val setup = settings.observe().first()

        assertTrue("l'adaptation est ce qui fait qu'un objectif reste juste", setup.enabled)
        assertNull(setup.lastAcceptedOn)
        assertNull(setup.lastIgnoredOn)
    }

    @Test
    fun `un etat repose se relit entier`() = runTest {
        // La restauration pose les trois cles ensemble.
        settings.restore(AdjustmentSetup(enabled = false, lastAcceptedOn = LUNDI, lastIgnoredOn = MARDI))

        val setup = settings.observe().first()
        assertFalse(setup.enabled)
        assertEquals(LUNDI, setup.lastAcceptedOn)
        assertEquals(MARDI, setup.lastIgnoredOn)
    }

    @Test
    fun `un etat repose efface ce qui etait la`() = runTest {
        // Reposer remplace, ne fusionne pas.
        settings.stop()
        settings.accepted(LUNDI)

        settings.restore(AdjustmentSetup())

        val setup = settings.observe().first()
        assertTrue(setup.enabled)
        assertNull(setup.lastAcceptedOn)
    }

    @Test
    fun `un ajustement accepte se relit`() = runTest {
        settings.accepted(LUNDI)

        assertEquals(LUNDI, settings.observe().first().lastAcceptedOn)
    }

    @Test
    fun `un refus n est pas un ajustement accepte`() = runTest {
        // Accepter et ignorer restent distincts.
        settings.ignored(LUNDI)

        val setup = settings.observe().first()

        assertEquals(LUNDI, setup.lastIgnoredOn)
        assertNull(setup.lastAcceptedOn)
    }

    @Test
    fun `ne plus proposer eteint l adaptation sans effacer les reponses`() = runTest {
        settings.accepted(LUNDI)
        settings.stop()

        val setup = settings.observe().first()

        assertFalse(setup.enabled)
        assertEquals(LUNDI, setup.lastAcceptedOn)
    }

    @Test
    fun `le flux se dement apres une ecriture`() = runTest {
        settings.ignored(LUNDI)
        settings.ignored(MARDI)

        assertEquals(MARDI, settings.observe().first().lastIgnoredOn)
    }

    @Test
    fun `une date illisible vaut aucune date`() = runTest {
        // Une date illisible vaut aucune date.
        preferences.edit().putString("adjustment.last_ignored", "hier matin").commit()

        assertNull(
            StoredAdjustmentSettings(preferences, TestDispatchers(UnconfinedTestDispatcher()))
                .observe()
                .first()
                .lastIgnoredOn,
        )
    }

    private companion object {
        val LUNDI: LocalDate = LocalDate.of(2026, 8, 17)
        val MARDI: LocalDate = LocalDate.of(2026, 8, 18)
    }
}
