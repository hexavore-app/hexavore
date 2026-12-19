package app.hexavore.feature.home

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Deux retours rapprochés depuis un écran poussé sur l'accueil, avec ou sans geste prédictif.
 * navigation-compose 2.8.4 lève IndexOutOfBoundsException dans le gestionnaire prédictif de
 * NavHost quand la pile n'a plus qu'une entrée ; la 2.8.5 corrige ce cas.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RetourPredictifRacineTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var nav: NavHostController
    private var round by mutableIntStateOf(0)

    private fun retour(geste: Boolean) {
        val dispatcher = rule.activity.onBackPressedDispatcher
        if (!geste) {
            dispatcher.onBackPressed()
        } else {
            val ev = BackEventCompat(0f, 0f, 0.5f, BackEventCompat.EDGE_LEFT)
            dispatcher.dispatchOnBackStarted(ev)
            dispatcher.dispatchOnBackProgressed(ev)
            dispatcher.onBackPressed()
        }
    }

    @Test
    fun deuxRetoursRapprochesNePlantentPasEtGardentLaRacine() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            key(round) {
                nav = rememberNavController()
                NavHost(navController = nav, startDestination = "accueil", exitTransition = { fadeOut(tween(700)) }) {
                    composable("accueil") { Box(Modifier.fillMaxSize()) }
                    composable("poids") { Box(Modifier.fillMaxSize()) }
                }
            }
        }
        rule.waitForIdle()
        for (geste in listOf(false, true)) {
            for (decalage in listOf(0L, 8L, 50L, 200L, 500L, 800L)) {
                rule.runOnIdle { round++ }
                rule.waitForIdle()
                rule.mainClock.advanceTimeBy(50)
                rule.runOnIdle { nav.navigate("poids") }
                rule.mainClock.advanceTimeBy(900)
                rule.runOnIdle { retour(geste) }
                rule.mainClock.advanceTimeBy(decalage)
                rule.runOnIdle { retour(geste) }
                rule.mainClock.advanceTimeBy(1500)
                rule.waitForIdle()
                assertEquals(
                    "geste=$geste decalage=${decalage}ms",
                    "accueil",
                    nav.currentBackStackEntry?.destination?.route,
                )
            }
        }
    }
}
