package app.hexavore.feature.home

import androidx.activity.ComponentActivity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.hexavore.core.ui.popKeepingRoot
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Deux fermetures rapprochées depuis un écran poussé sur l'accueil : la seconde arrive pendant
 * la sortie du premier. Sans garde, elle retirait l'accueil et l'écran restait vide.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PopKeepingRootTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var nav: NavHostController

    @Test
    fun laRacineResisteAUneFermetureDoubleePendantLaSortie() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            nav = rememberNavController()
            NavHost(navController = nav, startDestination = "accueil", exitTransition = { fadeOut(tween(700)) }) {
                composable("accueil") { Box(Modifier.fillMaxSize()) }
                composable("poids") { Box(Modifier.fillMaxSize()) }
            }
        }
        rule.waitForIdle()
        rule.runOnIdle { nav.navigate("poids") }
        rule.mainClock.advanceTimeBy(900)
        rule.runOnIdle { nav.popKeepingRoot() }
        rule.mainClock.advanceTimeBy(200)
        rule.runOnIdle { nav.popKeepingRoot() }
        rule.mainClock.advanceTimeBy(1500)
        rule.waitForIdle()
        assertEquals("accueil", nav.currentBackStackEntry?.destination?.route)
    }
}
