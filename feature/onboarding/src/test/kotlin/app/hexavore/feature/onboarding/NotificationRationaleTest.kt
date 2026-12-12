package app.hexavore.feature.onboarding

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import app.hexavore.core.uitesting.Compteur
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** L'explication avant la boîte d'Android : chaque bouton mène où il dit. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NotificationRationaleTest {
    @get:Rule
    val compose = createComposeRule()

    private val accepte = Compteur()
    private val refuse = Compteur()
    private val ferme = Compteur()

    @Test
    fun `continuer mene a la demande d Android`() {
        montre()
        compose.assertAccessible()

        compose.onNodeWithTag(OnboardingTestTags.NOTIFICATION_ACCEPT).performClick()

        assertEquals(1, accepte.fois)
        assertEquals(0, refuse.fois)
    }

    @Test
    fun `pas maintenant termine sans rien demander`() {
        montre()

        compose.onNodeWithTag(OnboardingTestTags.NOTIFICATION_DECLINE).performClick()

        assertEquals(1, refuse.fois)
        assertEquals(0, accepte.fois)
    }

    private fun montre() = compose.setEcran {
        NotificationRationaleDialog(onAccept = accepte.rappel, onDecline = refuse.rappel, onDismiss = ferme.rappel)
    }
}
