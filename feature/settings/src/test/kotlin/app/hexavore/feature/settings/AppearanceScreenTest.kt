package app.hexavore.feature.settings

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.hexavore.core.uitesting.Appels
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import app.hexavore.domain.appearance.DishDisplayStyle
import app.hexavore.domain.appearance.ThemeMode
import app.hexavore.domain.language.LanguageMode
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.progress.GrowthKind
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** L'apparence : le choix en cours se voit coché, et chaque autre part vers le modèle. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppearanceScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `chaque reglage montre son choix et transmet le nouveau`() {
        val choix = Appels<Any>()
        compose.setEcran {
            AppearanceScreen(
                state = AppearanceUiState(),
                onLanguage = choix::recoit,
                onTheme = choix::recoit,
                onUnits = choix::recoit,
                onDishStyle = choix::recoit,
                onGrowthKind = choix::recoit,
                onClose = {},
            )
        }
        compose.assertAccessible(CHOIX)

        listOf<Any>(LanguageMode.System, ThemeMode.SYSTEM, UnitSystem.METRIC, DishDisplayStyle.SIMPLE, GrowthKind.PLANT)
            .forEach { compose.onNodeWithTag(SettingsTestTags.choice(it)).performScrollTo().assertIsSelected() }

        val autres = listOf<Any>(
            LanguageMode.ALL.last(),
            ThemeMode.DARK,
            UnitSystem.IMPERIAL,
            DishDisplayStyle.DETAILED,
            GrowthKind.CRYSTAL,
        )
        autres.forEach { compose.onNodeWithTag(SettingsTestTags.choice(it)).performScrollTo().performClick() }
        assertEquals(autres, choix.tous)
    }

    private companion object {
        /**
         * Les lignes de choix font 32 dp : les douze portées à 48 dp allongeraient l'écran
         * de près de 200 dp. Choix laissé à l'auteur, signalé dans la PR du lot 3.
         */
        val CHOIX: Set<String> = (
            LanguageMode.ALL + ThemeMode.entries + UnitSystem.entries + DishDisplayStyle.entries + GrowthKind.entries
            ).map(SettingsTestTags::choice).toSet()
    }
}
