package app.hexavore.data.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hexavore.core.testing.TestDispatchers
import app.hexavore.domain.progress.GrowthKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * La tendance sous la courbe de poids : allumée d'abord, puis retenue par une nouvelle
 * instance.
 */
@RunWith(RobolectricTestRunner::class)
class StoredAppearanceSettingsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val dispatchers = TestDispatchers(UnconfinedTestDispatcher())
    private val file = context.getSharedPreferences("appearance-test", Context.MODE_PRIVATE)

    @Test
    fun `la tendance est tracee tant que rien n a ete choisi`() = runTest {
        assertEquals(true, StoredAppearanceSettings(file, dispatchers).observeWeightTrend().first())
    }

    @Test
    fun `le choix de la case survit a l objet qui l a ecrit`() = runTest {
        StoredAppearanceSettings(file, dispatchers).setWeightTrend(shown = false)

        // Un second magasin sur le meme fichier : c'est ce qu'est un redemarrage.
        assertEquals(false, StoredAppearanceSettings(file, dispatchers).observeWeightTrend().first())
    }

    @Test
    fun `ce qui pousse est la plante tant que rien n a ete choisi`() = runTest {
        assertEquals(GrowthKind.PLANT, StoredAppearanceSettings(file, dispatchers).observeGrowthKind().first())
    }

    @Test
    fun `le cristal choisi survit a l objet qui l a ecrit`() = runTest {
        StoredAppearanceSettings(file, dispatchers).setGrowthKind(GrowthKind.CRYSTAL)

        assertEquals(GrowthKind.CRYSTAL, StoredAppearanceSettings(file, dispatchers).observeGrowthKind().first())
    }

    @Test
    fun `un nom inconnu retombe sur la plante`() = runTest {
        file.edit().putString("appearance.growth_kind", "CACTUS").commit()

        assertEquals(GrowthKind.PLANT, StoredAppearanceSettings(file, dispatchers).observeGrowthKind().first())
    }
}
