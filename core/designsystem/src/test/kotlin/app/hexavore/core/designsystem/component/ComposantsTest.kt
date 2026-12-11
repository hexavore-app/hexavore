package app.hexavore.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import app.hexavore.core.designsystem.DesignSystemTestTags
import app.hexavore.core.uitesting.Appels
import app.hexavore.core.uitesting.Compteur
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import app.hexavore.domain.goal.AdjustmentSuggestion
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.profile.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Les composants partagés qui portent un geste : ils répondent, et se laissent lire. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComposantsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `un bouton indisponible repond encore, un bouton desactive non`() {
        val appuis = Appels<NeonButtonAvailability>()
        compose.setEcran {
            androidx.compose.foundation.layout.Column {
                NeonButtonAvailability.entries.forEach { dispo ->
                    NeonButton(
                        text = dispo.name,
                        onClick = { appuis.recoit(dispo) },
                        availability = dispo,
                        modifier = Modifier.testTag(dispo.name),
                    )
                }
            }
        }
        compose.assertAccessible()

        NeonButtonAvailability.entries.forEach { compose.onNodeWithTag(it.name).performClick() }
        compose.onNodeWithTag(NeonButtonAvailability.UNAVAILABLE.name).assertIsEnabled()
        compose.onNodeWithTag(NeonButtonAvailability.DISABLED.name).assertIsNotEnabled()
        assertEquals(
            NeonButtonAvailability.entries - NeonButtonAvailability.DISABLED,
            appuis.tous,
        )
    }

    @Test
    fun `la carte de correction porte ses trois reponses`() {
        val reponses = Appels<String>()
        compose.setEcran {
            AdjustmentCard(
                suggestion = AdjustmentSuggestion(
                    actualWeeklyKg = -0.1,
                    aimedWeeklyKg = -0.5,
                    current = OBJECTIF,
                    proposed = OBJECTIF.copy(kcal = OBJECTIF.kcal - 300),
                ),
                units = UnitSystem.METRIC,
                onAccept = { reponses.recoit("accepter") },
                onIgnore = { reponses.recoit("ignorer") },
                onStop = { reponses.recoit("arreter") },
            )
        }
        compose.assertAccessible()

        compose.onNodeWithTag(DesignSystemTestTags.ADJUST_ACCEPT).performClick()
        compose.onNodeWithTag(DesignSystemTestTags.ADJUST_IGNORE).performClick()
        compose.onNodeWithTag(DesignSystemTestTags.ADJUST_STOP).performClick()
        assertEquals(listOf("accepter", "ignorer", "arreter"), reponses.tous)
    }

    @Test
    fun `une celebration finit seule, une seule fois`() {
        val fin = Compteur()
        compose.setEcran { Celebration(title = "Palier", subtitle = "Sept jours", onDone = fin.rappel) }

        compose.mainClock.advanceTimeBy(60_000)
        compose.onNodeWithTag(DesignSystemTestTags.CELEBRATION).performClick()
        compose.waitForIdle()
        assertEquals(1, fin.fois)
    }

    @Test
    fun `une celebration touchee finit tout de suite`() {
        val fin = Compteur()
        compose.mainClock.autoAdvance = false
        compose.setEcran { Celebration(title = "Palier", subtitle = "Sept jours", onDone = fin.rappel) }

        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag(DesignSystemTestTags.CELEBRATION).performClick()
        compose.mainClock.advanceTimeByFrame()
        assertEquals(1, fin.fois)
    }

    private companion object {
        val OBJECTIF =
            DailyGoal(kcal = 2_200.0, protein = 120.0, carbs = 250.0, sugars = 50.0, fat = 70.0, fiber = 30.0)
    }
}
