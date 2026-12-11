package app.hexavore.feature.settings

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.hexavore.core.uitesting.Appels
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
import java.time.LocalDateTime

/** La sauvegarde : emporter part tout de suite, les gestes qui remplacent passent par une boîte. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackupScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val gestes = Appels<String>()

    @Test
    fun `exporter part sans boite, restaurer et revenir demandent confirmation`() {
        montre(BackupUiState(undoSince = LocalDateTime.of(2026, 12, 10, 9, 30)))
        compose.assertAccessible()

        compose.onNodeWithTag(SettingsTestTags.EXPORT).performScrollTo().performClick()
        assertEquals(listOf(EXPORT), gestes.tous)

        compose.onNodeWithTag(SettingsTestTags.IMPORT).performScrollTo().performClick()
        compose.assertAccessible()
        compose.onNodeWithTag(SettingsTestTags.DIALOG_CANCEL).performClick()
        assertEquals(listOf(EXPORT), gestes.tous)
        compose.onNodeWithTag(SettingsTestTags.IMPORT).performScrollTo().performClick()
        compose.onNodeWithTag(SettingsTestTags.DIALOG_CONFIRM).performClick()

        compose.onNodeWithTag(SettingsTestTags.UNDO).performScrollTo().performClick()
        compose.onNodeWithTag(SettingsTestTags.DIALOG_CONFIRM).performClick()

        assertEquals(listOf(EXPORT, IMPORT, UNDO), gestes.tous)
    }

    @Test
    fun `sans restauration recente, revenir en arriere ne se propose pas`() {
        montre(BackupUiState())

        compose.onNodeWithTag(SettingsTestTags.UNDO).assertDoesNotExist()
    }

    @Test
    fun `pendant un travail, aucun geste ne part`() {
        montre(BackupUiState(busy = true))

        listOf(SettingsTestTags.EXPORT, SettingsTestTags.IMPORT, SettingsTestTags.ERASE)
            .forEach { compose.onNodeWithTag(it).performScrollTo().assertIsNotEnabled() }
    }

    private fun montre(etat: BackupUiState) = compose.setEcran {
        BackupScreen(
            state = etat,
            onExport = { gestes.recoit(EXPORT) },
            onImport = { gestes.recoit(IMPORT) },
            onUndo = { gestes.recoit(UNDO) },
            onErase = { gestes.recoit(ERASE) },
            onMessageShown = {},
            onClose = {},
        )
    }

    private companion object {
        const val EXPORT = "exporter"
        const val IMPORT = "restaurer"
        const val UNDO = "revenir"
        const val ERASE = "effacer"
    }
}
