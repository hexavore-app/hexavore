package app.hexavore.feature.settings

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.hexavore.core.designsystem.DesignSystemTestTags
import app.hexavore.core.uitesting.Appels
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import app.hexavore.domain.food.CONTRIBUTION_OFFERED
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Le hub des réglages : chaque section s'ouvre, et la croix referme. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsHubScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `chaque section ouvre la sienne`() {
        val ouvertes = Appels<String>()
        compose.setEcran {
            SettingsHubScreen(
                sections = SettingsSections(
                    onOpenProfile = { ouvertes.recoit(SettingsTestTags.SECTION_PROFILE) },
                    onOpenAi = { ouvertes.recoit(SettingsTestTags.SECTION_AI) },
                    onOpenContribution = { ouvertes.recoit(SettingsTestTags.SECTION_CONTRIBUTION) },
                    onOpenBackup = { ouvertes.recoit(SettingsTestTags.SECTION_BACKUP) },
                    onOpenPhotos = { ouvertes.recoit(SettingsTestTags.SECTION_PHOTOS) },
                    onOpenNotices = { ouvertes.recoit(SettingsTestTags.SECTION_NOTICES) },
                    onOpenAppearance = { ouvertes.recoit(SettingsTestTags.SECTION_APPEARANCE) },
                    onOpenFavorites = { ouvertes.recoit(SettingsTestTags.SECTION_FAVORITES) },
                    onOpenContact = { ouvertes.recoit(SettingsTestTags.SECTION_CONTACT) },
                    onOpenAbout = { ouvertes.recoit(SettingsTestTags.SECTION_ABOUT) },
                ),
                onClose = { ouvertes.recoit(DesignSystemTestTags.CLOSE) },
                aiFlagged = true,
            )
        }
        compose.assertAccessible()

        val attendues = SECTIONS.filter { it != SettingsTestTags.SECTION_CONTRIBUTION || CONTRIBUTION_OFFERED }
        attendues.forEach { compose.onNodeWithTag(it).performScrollTo().performClick() }
        if (!CONTRIBUTION_OFFERED) compose.onNodeWithTag(SettingsTestTags.SECTION_CONTRIBUTION).assertDoesNotExist()
        compose.onNodeWithTag(DesignSystemTestTags.CLOSE).performClick()

        assertEquals(attendues + DesignSystemTestTags.CLOSE, ouvertes.tous)
    }

    private companion object {
        val SECTIONS = listOf(
            SettingsTestTags.SECTION_PROFILE,
            SettingsTestTags.SECTION_AI,
            SettingsTestTags.SECTION_FAVORITES,
            SettingsTestTags.SECTION_CONTRIBUTION,
            SettingsTestTags.SECTION_BACKUP,
            SettingsTestTags.SECTION_PHOTOS,
            SettingsTestTags.SECTION_NOTICES,
            SettingsTestTags.SECTION_APPEARANCE,
            SettingsTestTags.SECTION_CONTACT,
            SettingsTestTags.SECTION_ABOUT,
        )
    }
}
