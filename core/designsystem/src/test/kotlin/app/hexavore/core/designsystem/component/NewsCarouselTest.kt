package app.hexavore.core.designsystem.component

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import app.hexavore.core.uitesting.Compteur
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import app.hexavore.domain.opening.Novelty
import app.hexavore.domain.progress.GrowthKind
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** La girouette : on la passe dès la première page, ou on la tourne jusqu'au bout. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NewsCarouselTest {
    @get:Rule
    val compose = createComposeRule()

    private val ferme = Compteur()

    @Test
    fun `passer ferme des la premiere page`() {
        montre(Novelty.entries)
        compose.assertAccessible()

        compose.onNodeWithTag(NewsCarouselTags.SKIP).performClick()

        assertEquals(1, ferme.fois)
    }

    @Test
    fun `chaque page se dessine et avance, la derniere ferme et ne propose plus de passer`() {
        montre(Novelty.entries)

        repeat(Novelty.entries.size - 1) {
            compose.onNodeWithTag(NewsCarouselTags.FORWARD).performClick()
            compose.waitForIdle()
        }
        assertEquals(0, ferme.fois)
        compose.onAllNodesWithTag(NewsCarouselTags.SKIP).assertCountEquals(0)

        compose.onNodeWithTag(NewsCarouselTags.FORWARD).performClick()

        assertEquals(1, ferme.fois)
    }

    @Test
    fun `toucher le cristal le choisit et tourne la page`() {
        montre(Novelty.entries)

        compose.onNodeWithTag(NewsCarouselTags.growth(GrowthKind.CRYSTAL)).performClick()
        compose.waitForIdle()

        assertEquals(listOf(GrowthKind.CRYSTAL), choisis)
        compose.onNodeWithTag(NewsCarouselTags.growth(GrowthKind.CRYSTAL)).assertIsNotDisplayed()
        assertEquals(0, ferme.fois)
    }

    private val choisis = mutableListOf<GrowthKind>()

    private fun montre(pages: List<Novelty>) = compose.setEcran {
        NewsCarousel(pages, stage = 3, chosen = null, onChoose = { choisis += it }, onClose = ferme.rappel)
    }
}
