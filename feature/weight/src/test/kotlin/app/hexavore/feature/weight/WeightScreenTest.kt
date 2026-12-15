package app.hexavore.feature.weight

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import app.hexavore.core.designsystem.DesignSystemTestTags
import app.hexavore.core.uitesting.Appels
import app.hexavore.core.uitesting.Compteur
import app.hexavore.core.uitesting.SDK_ROBOLECTRIC
import app.hexavore.core.uitesting.TELEPHONE
import app.hexavore.core.uitesting.assertAccessible
import app.hexavore.core.uitesting.setEcran
import app.hexavore.domain.profile.UnitSystem
import app.hexavore.domain.usecase.TrendPoint
import app.hexavore.domain.usecase.WeightTrend
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Le journal de poids, par ses états : chacun se montre, répond, et se laisse lire. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SDK_ROBOLECTRIC], qualifiers = TELEPHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeightScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val aujourdHui = LocalDate.of(2026, 12, 11)

    @Test
    fun `un journal vide dit quoi faire`() {
        montre(charge(emptyList()))

        compose.onNodeWithTag(WeightTestTags.EMPTY).assertIsDisplayed()
        compose.assertAccessible()
    }

    @Test
    fun `un echec de lecture se dit, distinct d un journal vide`() {
        montre(WeightUiState.Error)

        compose.onNodeWithTag(WeightTestTags.UNREADABLE).assertIsDisplayed()
        compose.onNodeWithTag(WeightTestTags.EMPTY).assertDoesNotExist()
        compose.assertAccessible()
    }

    @Test
    fun `une seule pesee dit que la courbe en demande deux`() {
        montre(charge(listOf(TrendPoint(aujourdHui, 80.0, 80.0))))

        compose.onNodeWithTag(WeightTestTags.CURVE_MISSING).assertExists()
        compose.onNodeWithTag(WeightTestTags.weighing(aujourdHui)).assertExists()
    }

    @Test
    fun `chaque pesee de la courbe se lit, et un appui montre sa bulle puis la retire`() {
        val points = (2L downTo 0L).map { TrendPoint(aujourdHui.minusDays(it * 3), 80.0 - it, 80.0 - it / 2.0) }
        montre(charge(points))

        points.forEach { point ->
            compose.onNodeWithTag(WeightTestTags.point(point.date))
                .assert(hasContentDescription("", substring = true))
        }
        compose.onNodeWithTag(WeightTestTags.SCRUB_BUBBLE).assertDoesNotExist()

        // Celle du milieu : le centre de celles des bords tombe sur le bord de la courbe.
        val milieu = points[1].date
        compose.onNodeWithTag(WeightTestTags.point(milieu)).performClick()
        compose.onNodeWithTag(WeightTestTags.SCRUB_BUBBLE).assertExists()
        compose.assertAccessible(exemptes(points))

        compose.onNodeWithTag(WeightTestTags.point(milieu)).performClick()
        compose.onNodeWithTag(WeightTestTags.SCRUB_BUBBLE).assertDoesNotExist()
    }

    @Test
    fun `appui long puis glisser fait suivre la bulle d une pesee a l autre`() {
        val points = (2L downTo 0L).map { TrendPoint(aujourdHui.minusDays(it * 3), 80.0 - it, 80.0 - it / 2.0) }
        montre(charge(points))

        val premier = compose.onNodeWithTag(WeightTestTags.point(points.first().date)).fetchSemanticsNode().boundsInRoot
        val dernier = compose.onNodeWithTag(WeightTestTags.point(points.last().date)).fetchSemanticsNode().boundsInRoot
        compose.onRoot().performTouchInput {
            down(premier.center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            moveTo(dernier.center)
        }
        compose.onNodeWithTag(WeightTestTags.SCRUB_BUBBLE).assertExists()
        compose.onRoot().performTouchInput { up() }
        compose.onNodeWithTag(WeightTestTags.SCRUB_BUBBLE).assertExists()
    }

    @Test
    fun `une pesee se supprime depuis son menu`() {
        val supprimees = Appels<TrendPoint>()
        val points = listOf(TrendPoint(aujourdHui.minusDays(7), 81.0, 81.0), TrendPoint(aujourdHui, 80.0, 80.4))
        montre(charge(points), retrait = WeighingRemoval(onDelete = supprimees::recoit))
        compose.assertAccessible(exemptes(points))

        compose.onNodeWithTag(WeightTestTags.weighing(aujourdHui)).performScrollTo().performClick()
        compose.assertAccessible(exemptes(points))
        compose.onNodeWithTag(WeightTestTags.DELETE).performClick()
        assertEquals(listOf(points.last()), supprimees.tous)
    }

    /*
     * La boîte d'ajout ne s'ouvre pas ici : sous Robolectric, un champ de saisie dans une
     * fenêtre de dialogue empêche Compose de se poser. Ses champs se testent hors d'elle.
     */

    @Test
    fun `le poids tape part en kilogrammes, virgule comprise`() {
        val poids = Appels<Double?>()
        champs(UnitSystem.METRIC, poids)

        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(WeightTestTags.FIELD))).performTextInput("82,5")
        assertEquals(82.5, poids.dernier!!, 0.001)
        compose.assertAccessible()
    }

    @Test
    fun `en livres, le poids tape est converti en kilogrammes`() {
        val poids = Appels<Double?>()
        champs(UnitSystem.IMPERIAL, poids)

        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(WeightTestTags.FIELD))).performTextInput("180")
        assertEquals(81.65, poids.dernier!!, 0.01)
    }

    @Test
    fun `la croix referme le journal`() {
        val fermeture = Compteur()
        montre(charge(emptyList()), onClose = fermeture.rappel)

        compose.onNodeWithTag(DesignSystemTestTags.CLOSE).performClick()
        assertEquals(1, fermeture.fois)
    }

    private fun champs(unites: UnitSystem, poids: Appels<Double?>) = compose.setEcran {
        RecordWeightFields(
            weightKg = null,
            date = aujourdHui,
            today = aujourdHui,
            units = unites,
            heightCm = null,
            onWeight = poids::recoit,
            onDate = {},
        )
    }

    private fun charge(points: List<TrendPoint>) =
        WeightUiState.Loaded(trend = WeightTrend(points), today = aujourdHui, units = UnitSystem.METRIC)

    private fun montre(
        etat: WeightUiState,
        onRecord: (LocalDate, Double) -> Unit = { _, _ -> },
        onClose: () -> Unit = {},
        retrait: WeighingRemoval = WeighingRemoval(),
    ) = compose.setEcran {
        WeightScreen(state = etat, today = aujourdHui, onRecord = onRecord, onClose = onClose, removal = retrait)
    }

    private companion object {
        /**
         * Les lignes de pesées (20 dp) et la case de la tendance (24 dp) : les porter à
         * 48 dp décalerait la page de plus que quelques dp. Choix laissé à l'auteur, signalé
         * dans la PR du lot 3.
         */
        fun exemptes(points: List<TrendPoint>): Set<String> =
            points.map { WeightTestTags.weighing(it.date) }.toSet() + WeightTestTags.TREND
    }
}
