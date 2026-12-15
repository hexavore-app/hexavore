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
import app.hexavore.domain.progress.Achievement.LevelReached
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
    fun `sans progression, chaque famille montre son premier palier, et la vitrine est vide`() {
        montre(Progress.NONE)

        Badge.Family.entries.forEach { family ->
            val premier = Badge.entries.first { it.family == family }
            compose.onNodeWithTag(ProgressTestTags.open(premier)).performScrollTo().assertExists()
        }
        Badge.entries.forEach { compose.onNodeWithTag(ProgressTestTags.taken(it)).assertDoesNotExist() }
        compose.onNodeWithTag(ProgressTestTags.STREAK).assertExists()
        compose.onNodeWithTag(ProgressTestTags.JOKERS).assertExists()
        compose.assertAccessible()
    }

    @Test
    fun `un palier pris va dans la vitrine, et sa famille montre le suivant`() {
        montre(Progress.NONE.copy(unlocked = mapOf(Badge.DISHES_10 to LocalDate.of(2026, 12, 1))))

        compose.onNodeWithTag(ProgressTestTags.taken(Badge.DISHES_10)).performScrollTo()
        compose.onNodeWithTag(ProgressTestTags.open(Badge.DISHES_10)).assertDoesNotExist()
        compose.onNodeWithTag(ProgressTestTags.open(Badge.DISHES_50)).assertExists()
        compose.onNodeWithTag(ProgressTestTags.GROWTH).assert(hasContentDescription("", substring = true))
    }

    @Test
    fun `une recompense qui attend se recupere d un toucher, hors de la vitrine`() {
        val recuperes = mutableListOf<Badge>()
        val pris = Progress.NONE.copy(
            unlocked = mapOf(Badge.FIRST_SCAN to LocalDate.of(2026, 12, 1)),
            claimable = setOf(Badge.FIRST_SCAN),
        )
        montre(pris, claims = ProgressClaims(onClaim = { recuperes += it }))

        compose.onNodeWithTag(ProgressTestTags.taken(Badge.FIRST_SCAN)).assertDoesNotExist()
        compose.onNodeWithTag(ProgressTestTags.claim(Badge.FIRST_SCAN)).performScrollTo().performClick()

        assertEquals(listOf(Badge.FIRST_SCAN), recuperes)
        compose.assertAccessible()
    }

    @Test
    fun `la recompense joue la jauge, puis rend la main`() {
        var rendue = 0
        val gain = ClaimGain(Badge.FIRST_SCAN, from = 90, to = 115, reached = null)
        compose.mainClock.autoAdvance = false
        montre(
            Progress.NONE.copy(points = 115),
            claims = ProgressClaims(gain = gain, onGainShown = { rendue++ }),
        )

        compose.mainClock.advanceTimeBy(VOL_ET_MONTEE_MILLIS)
        assertEquals(1, rendue)
    }

    @Test
    fun `un niveau passe se fete par-dessus l ecran`() {
        montre(Progress.NONE, claims = ProgressClaims(celebrating = LevelReached(level = 2, newStage = 1)))

        compose.onNodeWithTag(DesignSystemTestTags.CELEBRATION).assertExists()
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

        /** Le vol, la montee, et de la marge. */
        const val VOL_ET_MONTEE_MILLIS = 3_000L
    }

    private fun montre(progress: Progress, onClose: () -> Unit = {}, claims: ProgressClaims = ProgressClaims()) =
        compose.setEcran { ProgressScreen(progress, GrowthKind.PLANT, onClose, claims = claims) }
}
