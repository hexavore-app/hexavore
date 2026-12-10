package app.hexavore.domain.usecase

import app.hexavore.core.testing.InMemoryProfiles
import app.hexavore.domain.profile.Activity
import app.hexavore.domain.profile.Sex
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.profile.UserProfile
import app.hexavore.domain.profile.WeeklySessions
import app.hexavore.domain.profile.WorkActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** Le système d'unités, lu et choisi au même endroit pour tous les écrans. */
class UnitSystemChoiceTest {
    private val profiles = InMemoryProfiles()

    @Test
    fun `sans profil, le metrique`() = runTest {
        // Sans profil : le metrique.
        assertEquals(UnitSystem.METRIC, ObserveUnitSystem(profiles)().first())
    }

    @Test
    fun `le profil dit lequel`() = runTest {
        profiles.save(profil(UnitSystem.IMPERIAL))

        assertEquals(UnitSystem.IMPERIAL, ObserveUnitSystem(profiles)().first())
    }

    @Test
    fun `choisir n ecrit que le reglage`() = runTest {
        // Rien d'autre ne bouge.
        profiles.save(profil(UnitSystem.METRIC))

        assertTrue(ChooseUnitSystem(profiles)(UnitSystem.IMPERIAL))

        val apres = profiles.observeProfile().first()!!
        assertEquals(UnitSystem.IMPERIAL, apres.unitSystem)
        assertEquals(profil(UnitSystem.IMPERIAL), apres, "seul le reglage a change, tout le reste est intact")
    }

    @Test
    fun `sans profil, choisir ne cree rien`() = runTest {
        // Sans profil, rien n'est ecrit.
        assertFalse(ChooseUnitSystem(profiles)(UnitSystem.IMPERIAL))

        assertEquals(null, profiles.observeProfile().first())
    }

    private fun profil(system: UnitSystem) = UserProfile(
        birthDate = LocalDate.of(1990, 5, 4),
        sex = Sex.MALE,
        heightCm = 178.0,
        activity = Activity(WorkActivity.ON_FEET, WeeklySessions(3)),
        unitSystem = system,
    )
}
