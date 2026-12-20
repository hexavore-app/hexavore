package app.hexavore.feature.home.tour

import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.setEcran
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Le tour, bulle par bulle : ce qu'il propose doit pouvoir se toucher. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GuidedTourTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `l etape de l IA sans cle montre ses deux boutons, entierement a l ecran`() {
        compose.setEcran {
            GuidedTour(
                step = TourStep.AI,
                anchors = TourAnchors(),
                scroll = rememberScrollState(),
                keyless = true,
                onNext = {},
                onConfigureAi = {},
                onFinish = {},
            )
        }

        // « Plus tard » et « Configurer » : les seuls boutons de la bulle.
        compose.onAllNodes(hasClickAction()).assertCountEquals(2)
        compose.onAllNodes(hasClickAction())[0].assertIsDisplayed()
        compose.onAllNodes(hasClickAction())[1].assertIsDisplayed()
    }
}
