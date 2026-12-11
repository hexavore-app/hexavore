package app.hexavore.feature.settings

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.hexavore.core.designsystem.DesignSystemTestTags
import app.hexavore.core.uitesting.Appels
import app.hexavore.core.uitesting.Compteur
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.diary.FavoriteComponent
import app.hexavore.domain.diary.FavoriteDish
import app.hexavore.domain.diary.FavoriteDishId
import app.hexavore.domain.diary.PhotoWeight
import app.hexavore.domain.diary.QuantityUnit
import app.hexavore.domain.notice.Notice
import app.hexavore.domain.nutrition.NutrientValues
import app.hexavore.domain.reminder.Reminder
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Les écrans courts des réglages : avis, photos, favoris, contact, à propos, clé. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AutresReglagesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `chaque avis, les astuces et chaque rappel se basculent par leur interrupteur nomme`() {
        val avis = Appels<Pair<Notice, Boolean>>()
        val astuces = Appels<Boolean>()
        val rappels = Appels<Pair<Reminder, Boolean>>()
        val premier = Notice.entries.first()
        compose.setEcran {
            NoticeSettingsScreen(
                state = NoticeUiState(enabled = Notice.entries.toSet() - premier),
                onToggle = { n, on -> avis.recoit(n to on) },
                onToggleTips = astuces::recoit,
                onToggleReminder = { r, on -> rappels.recoit(r to on) },
                onReminderTime = { _, _ -> },
                onClose = {},
            )
        }
        compose.assertAccessible()

        compose.onNodeWithTag(SettingsTestTags.notice(premier)).performScrollTo().assertIsOff().performClick()
        compose.onNodeWithTag(SettingsTestTags.TIPS).performScrollTo().assertIsOn().performClick()
        val rappel = Reminder.entries.first()
        compose.onNodeWithTag(SettingsTestTags.reminder(rappel)).performScrollTo().performClick()
        compose.onNodeWithTag(SettingsTestTags.reminderTime(rappel)).performScrollTo()

        assertEquals(listOf(premier to true), avis.tous)
        assertEquals(listOf(false), astuces.tous)
        assertEquals(1, rappels.tous.size)
    }

    @Test
    fun `les photos se gardent ou non, et s effacent apres confirmation`() {
        val garde = Appels<Boolean>()
        val efface = Compteur()
        compose.setEcran {
            PhotoSettingsScreen(
                state = PhotoSettingsUiState(keeping = true, weight = PhotoWeight(count = 3, bytes = 2_000_000)),
                onKeeping = garde::recoit,
                onPurge = efface.rappel,
                onClose = {},
            )
        }
        compose.assertAccessible()

        compose.onNodeWithTag(SettingsTestTags.PHOTOS_KEEPING).performClick()
        compose.onNodeWithTag(SettingsTestTags.PHOTOS_ERASE).performScrollTo().performClick()
        compose.assertAccessible()
        compose.onNodeWithTag(SettingsTestTags.DIALOG_CANCEL).performClick()
        assertEquals(0, efface.fois)
        compose.onNodeWithTag(SettingsTestTags.PHOTOS_ERASE).performScrollTo().performClick()
        compose.onNodeWithTag(SettingsTestTags.DIALOG_CONFIRM).performClick()

        assertEquals(listOf(false), garde.tous)
        assertEquals(1, efface.fois)
    }

    @Test
    fun `sans photo, rien ne s efface`() {
        compose.setEcran { PhotoSettingsScreen(PhotoSettingsUiState(), onKeeping = {}, onPurge = {}, onClose = {}) }

        compose.onNodeWithTag(SettingsTestTags.PHOTOS_ERASE).assertDoesNotExist()
    }

    @Test
    fun `un favori s ouvre pour etre modifie`() {
        val ouverts = Appels<FavoriteDishId>()
        val favori = FavoriteDish(
            id = FavoriteDishId("fav-1"),
            name = "Petit-déjeuner",
            components = listOf(
                FavoriteComponent(
                    name = "Pain",
                    quantity = 60.0,
                    unit = QuantityUnit.Gram,
                    grams = 60.0,
                    values = NutrientValues(kcal = 160.0),
                ),
            ),
        )
        compose.setEcran {
            FavoritesSettingsScreen(FavoritesUiState.Loaded(listOf(favori)), onClose = {}, onEdit = ouverts::recoit)
        }
        compose.assertAccessible()

        compose.onNodeWithTag(SettingsTestTags.favorite(favori.id)).performClick()
        assertEquals(listOf(favori.id), ouverts.tous)
    }

    @Test
    fun `le contact et l a propos se lisent, et se referment`() {
        val fermeture = Compteur()
        compose.setEcran { ContactScreen(onClose = fermeture.rappel) }
        compose.assertAccessible()
        compose.onNodeWithTag(SettingsTestTags.link(SITE_URL)).assertExists()
        compose.onNodeWithTag(SettingsTestTags.link(GITHUB_URL)).performScrollTo()
        compose.onNodeWithTag(DesignSystemTestTags.CLOSE).performClick()
        assertEquals(1, fermeture.fois)
    }

    @Test
    fun `l a propos se lit`() {
        compose.setEcran { AboutScreen(version = "1.3.0", onClose = {}) }
        compose.assertAccessible()
    }

    @Test
    fun `l ecran de la cle se lit, et revient`() {
        val retour = Compteur()
        compose.setEcran {
            AiKeyRetrievalScreen(
                provider = AiProvider.entries.first {
                    it.consoleUrl.isNotEmpty()
                },
                onClose = retour.rappel,
            )
        }
        compose.assertAccessible()

        compose.onNodeWithTag(SettingsTestTags.KEY_OPEN_SITE).performScrollTo()
        compose.onNodeWithTag(SettingsTestTags.KEY_BACK).performScrollTo().performClick()
        assertEquals(1, retour.fois)
    }
}
