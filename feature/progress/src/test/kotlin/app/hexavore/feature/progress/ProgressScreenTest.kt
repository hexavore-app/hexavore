package app.hexavore.feature.progress

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.hexavore.core.designsystem.DesignSystemTestTags
import app.hexavore.core.uitesting.Compteur
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Progress
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** La progression : ce qui pousse, puis les paliers, pris ou à prendre. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProgressScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `sans progression, chaque palier est a prendre`() {
        montre(Progress.NONE)

        Badge.entries.forEach { badge ->
            compose.onNodeWithTag(ProgressTestTags.open(badge)).assertExists()
            compose.onNodeWithTag(ProgressTestTags.taken(badge)).assertDoesNotExist()
        }
        compose.assertAccessible()
    }

    @Test
    fun `un palier pris se distingue, et ce qui pousse se decrit`() {
        val pris = Badge.entries.first()
        montre(Progress.NONE.copy(unlocked = mapOf(pris to LocalDate.of(2026, 12, 1))))

        compose.onNodeWithTag(ProgressTestTags.taken(pris)).performScrollTo()
        compose.onNodeWithTag(ProgressTestTags.open(pris)).assertDoesNotExist()
        compose.onNodeWithTag(ProgressTestTags.GROWTH).assert(hasContentDescription("", substring = true))
    }

    @Test
    fun `ce qui pousse se touche, et rebondit sans rien changer d autre`() {
        montre(Progress.NONE)
        compose.mainClock.autoAdvance = false

        compose.onNodeWithTag(ProgressTestTags.GROWTH).assertHasClickAction().performClick()
        compose.mainClock.advanceTimeBy(REBOND_MILLIS)
        // Un second toucher en plein rebond le relance, sans rien casser.
        compose.onNodeWithTag(ProgressTestTags.GROWTH).performClick()
        compose.mainClock.advanceTimeBy(REBOND_MILLIS * 4)
        compose.onNodeWithTag(ProgressTestTags.GROWTH).assert(hasContentDescription("", substring = true))
        compose.assertAccessible()
    }

    @Test
    fun `la croix referme l ecran`() {
        val fermeture = Compteur()
        montre(Progress.NONE, onClose = fermeture.rappel)

        compose.onNodeWithTag(DesignSystemTestTags.CLOSE).performClick()
        assertEquals(1, fermeture.fois)
    }

    private companion object {
        const val REBOND_MILLIS = 200L
    }

    private fun montre(progress: Progress, onClose: () -> Unit = {}) =
        compose.setEcran { ProgressScreen(progress, GrowthKind.PLANT, onClose) }
}
