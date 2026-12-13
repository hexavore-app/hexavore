package app.hexavore.feature.onboarding

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.hexavore.core.testing.FixedClock
import app.hexavore.core.testing.FixedSystemLanguages
import app.hexavore.core.testing.InMemoryGoals
import app.hexavore.core.testing.InMemoryProfiles
import app.hexavore.core.testing.InMemoryReminderSettings
import app.hexavore.core.testing.InMemoryWeightLog
import app.hexavore.core.testing.SequentialIdGenerator
import app.hexavore.core.uitesting.Compteur
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.activeEnBas
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import app.hexavore.domain.goal.GoalStrategy
import app.hexavore.domain.profile.Sex
import app.hexavore.domain.profile.WeeklySessions
import app.hexavore.domain.profile.WorkActivity
import app.hexavore.domain.usecase.CalculateDailyGoal
import app.hexavore.domain.usecase.ReviseGoal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Le premier lancement, avec le vrai modèle : chaque étape se montre, se laisse lire, et
 * ne s'ouvre qu'une fois ses réponses données.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OnboardingScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val clock = FixedClock.atNoon(AUJOURD_HUI)
    private val termine = Compteur()
    private val restauration = Compteur()
    private lateinit var modele: OnboardingViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        modele = OnboardingViewModel(
            revise = ReviseGoal(
                InMemoryProfiles(),
                InMemoryWeightLog(),
                InMemoryGoals(),
                clock,
                SequentialIdGenerator("goal"),
            ),
            calculate = CalculateDailyGoal(clock),
            clock = clock,
            reminders = InMemoryReminderSettings(),
            languages = FixedSystemLanguages(),
        )
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `l accueil retient tant que l avertissement n est pas accepte`() {
        montre()
        compose.assertAccessible()
        compose.onNodeWithTag(OnboardingTestTags.BACK).assertDoesNotExist()

        compose.onNodeWithTag(OnboardingTestTags.NEXT).activeEnBas()
        assertEquals(OnboardingStep.WELCOME, modele.uiState.value.step)
        compose.onNodeWithTag(OnboardingTestTags.MISSING).assertExists()

        // Un nouveau telephone : la restauration, avant tout le reste.
        compose.onNodeWithTag(OnboardingTestTags.RESTORE).performScrollTo().performClick()
        assertEquals(1, restauration.fois)

        compose.onNodeWithTag(OnboardingTestTags.DISCLAIMER).performScrollTo().performClick()
        compose.onNodeWithTag(OnboardingTestTags.MISSING).assertDoesNotExist()
        compose.onNodeWithTag(OnboardingTestTags.NEXT).activeEnBas()
        assertEquals(OnboardingStep.ABOUT_YOU, modele.uiState.value.step)
        compose.onNodeWithTag(OnboardingTestTags.BACK).assertExists()
    }

    @Test
    fun `chaque etape se lit, jusqu aux objectifs, et le depart termine`() {
        montre()
        modele.onAnswers(REPONSES)

        repeat(OnboardingStep.COUNT - 1) {
            compose.assertAccessible()
            compose.onNodeWithTag(OnboardingTestTags.NEXT).activeEnBas()
        }
        assertEquals(OnboardingStep.RESULT, modele.uiState.value.step)
        compose.assertAccessible()
        compose.onNodeWithTag(OnboardingTestTags.NEXT).assertDoesNotExist()

        compose.onNodeWithTag(OnboardingTestTags.FINISH).activeEnBas()
        compose.waitUntil { termine.fois == 1 }
    }

    @Test
    fun `l activite se choisit d un toucher, et le retour ramene en arriere`() {
        montre()
        modele.onAnswers(REPONSES.copy(work = null))
        modele.onNext()
        modele.onNext()
        assertEquals(OnboardingStep.ACTIVITY, modele.uiState.value.step)

        compose.onNodeWithTag(OnboardingTestTags.work(WorkActivity.DESK)).performScrollTo().performClick()
        assertEquals(WorkActivity.DESK, modele.uiState.value.answers.work)

        compose.onNodeWithTag(OnboardingTestTags.BACK).activeEnBas()
        assertEquals(OnboardingStep.ABOUT_YOU, modele.uiState.value.step)
    }

    @Test
    fun `sans objectifs calculables, l ecran le dit, et un echec d ecriture aussi`() {
        compose.setEcran {
            OnboardingScreen(
                OnboardingUiState(today = AUJOURD_HUI, step = OnboardingStep.RESULT, plan = null, failed = true),
                actions(),
            )
        }

        compose.onNodeWithTag(OnboardingTestTags.RESULT_UNAVAILABLE).assertIsDisplayed()
        compose.onNodeWithTag(OnboardingTestTags.SAVE_FAILED).assertExists()
    }

    private fun montre() = compose.setEcran {
        val etat by modele.uiState.collectAsState()
        OnboardingScreen(etat, actions())
    }

    /** Les gestes branchés comme la route les branche. */
    private fun actions() = OnboardingActions(
        onAnswers = modele::onAnswers,
        onUseReachableDate = modele::onUseReachableDate,
        onNext = modele::onNext,
        onBack = modele::onBack,
        onFinish = { modele.onFinish(termine.rappel) },
        onRestore = restauration.rappel,
    )

    private companion object {
        val AUJOURD_HUI: LocalDate = LocalDate.of(2026, 8, 10)

        /** L'exemple de docs/nutrition.md : homme, 35 ans, 182 cm, 88 kg, 80 kg en 6 mois. */
        val REPONSES = OnboardingAnswers(
            disclaimerAccepted = true,
            birthDate = LocalDate.of(1991, 3, 4),
            sex = Sex.MALE,
            heightCm = 182.0,
            currentWeightKg = 88.0,
            work = WorkActivity.ON_FEET,
            sessions = WeeklySessions(3),
            strategy = GoalStrategy.LOSE,
            targetWeightKg = 80.0,
            targetDate = AUJOURD_HUI.plusDays(182),
        )
    }
}
