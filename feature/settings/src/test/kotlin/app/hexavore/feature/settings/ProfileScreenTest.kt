package app.hexavore.feature.settings

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.core.testing.InMemoryProfiles
import app.hexavore.core.testing.InMemoryWeightLog
import app.hexavore.core.testing.SequentialIdGenerator
import app.hexavore.core.uitesting.Compteur
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.activeEnBas
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import app.hexavore.domain.goal.Goal
import app.hexavore.domain.goal.GoalId
import app.hexavore.domain.goal.GoalOrigin
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.profile.Activity
import app.hexavore.domain.profile.Sex
import app.hexavore.domain.profile.UserProfile
import app.hexavore.domain.profile.WeeklySessions
import app.hexavore.domain.profile.WeightEntry
import app.hexavore.domain.profile.WorkActivity
import app.hexavore.domain.usecase.CalculateDailyGoal
import app.hexavore.domain.usecase.GoalRequest
import app.hexavore.domain.usecase.ReviseGoal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Le profil, avec le vrai modèle : on consulte, le crayon ouvre l'édition, on renonce. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProfileScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val clock = FixedClock.atNoon(AUJOURD_HUI)
    private val fermeture = Compteur()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `on consulte d abord, le crayon ouvre l edition, et chaque etat se lit`() {
        val modele = modele()
        montre(modele)
        compose.assertAccessible()
        compose.onNodeWithTag(SettingsTestTags.PROFILE_SAVE).assertDoesNotExist()

        compose.onNodeWithTag(SettingsTestTags.PROFILE_EDIT).performClick()
        assertTrue(modele.uiState.value.editing)
        compose.onNodeWithTag(SettingsTestTags.PROFILE_EDIT).assertDoesNotExist()
        compose.assertAccessible()

        compose.onNodeWithTag(SettingsTestTags.PROFILE_CLOSE).activeEnBas()
        assertEquals(1, fermeture.fois)
    }

    @Test
    fun `un profil illisible le dit, sans crayon ni formulaire`() {
        montre(modele(illisible = true))

        compose.onNodeWithTag(SettingsTestTags.PROFILE_UNREADABLE).assertIsDisplayed()
        compose.onNodeWithTag(SettingsTestTags.PROFILE_EDIT).assertDoesNotExist()
        compose.onNodeWithTag(SettingsTestTags.PROFILE_CLOSE).assertDoesNotExist()
    }

    private fun modele(illisible: Boolean = false): ProfileViewModel {
        val profiles = InMemoryProfiles(PROFIL)
        val weights = InMemoryWeightLog(listOf(WeightEntry(AUJOURD_HUI.minusDays(3), POIDS)))
        val calculate = CalculateDailyGoal(clock)
        val goals = InMemoryGoals(
            listOf(
                Goal(
                    id = GoalId("goal-initial"),
                    startedAt = AUJOURD_HUI.minusMonths(1),
                    origin = GoalOrigin.CALCULATED,
                    strategy = DEMANDE.strategy,
                    targetWeightKg = DEMANDE.targetWeightKg,
                    targetDate = DEMANDE.targetDate,
                    daily = calculate(PROFIL, DEMANDE).goal,
                ),
            ),
            failure = illisible,
        )
        return ProfileViewModel(
            profiles = profiles,
            weights = weights,
            goals = goals,
            calculate = calculate,
            reviseGoal = ReviseGoal(profiles, weights, goals, clock, SequentialIdGenerator("goal")),
            clock = clock,
        )
    }

    private fun montre(modele: ProfileViewModel) = compose.setEcran {
        val etat by modele.uiState.collectAsState()
        ProfileScreen(
            state = etat,
            actions = ProfileActions(
                onEdit = modele::onEdit,
                onForm = modele::onForm,
                onManual = modele::onManual,
                onMacroChange = modele::onMacroChange,
                onSave = { modele.onSave(fermeture.rappel) },
                onConfirm = { modele.onConfirm(fermeture.rappel) },
                onDismissConfirmation = modele::onDismissConfirmation,
                onClose = fermeture.rappel,
            ),
        )
    }

    private companion object {
        val AUJOURD_HUI: LocalDate = LocalDate.of(2026, 8, 10)
        const val POIDS = 88.0

        val PROFIL = UserProfile(
            birthDate = LocalDate.of(1991, 3, 4),
            sex = Sex.MALE,
            heightCm = 182.0,
            activity = Activity(WorkActivity.ON_FEET, WeeklySessions(3)),
        )

        val DEMANDE = GoalRequest(
            strategy = GoalStrategy.LOSE,
            currentWeightKg = POIDS,
            targetWeightKg = 80.0,
            targetDate = AUJOURD_HUI.plusDays(182),
        )
    }
}
