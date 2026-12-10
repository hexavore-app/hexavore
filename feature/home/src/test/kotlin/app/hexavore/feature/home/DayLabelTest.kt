package app.hexavore.feature.home

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** Ce que le titre dit du jour, et sa progression pendant le glissement. */
class DayLabelTest {
    @Test
    fun `aujourd hui se dit par son nom, qu il soit porte ou sous-entendu`() {
        // La date du jour se dit comme `null`.
        assertEquals(DayLabel.Today, dayLabelOf(day = null, today = JOUR))
        assertEquals(DayLabel.Today, dayLabelOf(day = JOUR, today = JOUR))
    }

    @Test
    fun `les deux jours qui ont un nom le portent`() {
        assertEquals(DayLabel.Yesterday, dayLabelOf(JOUR.minusDays(1), JOUR))
        assertEquals(DayLabel.BeforeYesterday, dayLabelOf(JOUR.minusDays(2), JOUR))
    }

    @Test
    fun `au-dela, la date reprend la main`() {
        // Au-dela d'hier, la date.
        val avant = JOUR.minusDays(3)

        assertEquals(DayLabel.On(avant), dayLabelOf(avant, JOUR))
    }

    @Test
    fun `hier traverse un changement de mois`() {
        // Par dates : le 1er mars, hier est le 28 fevrier.
        val premierMars = LocalDate.of(2026, 3, 1)

        assertEquals(DayLabel.Yesterday, dayLabelOf(LocalDate.of(2026, 2, 28), premierMars))
    }

    @Test
    fun `sans largeur connue, le titre ne bouge pas`() {
        // Avant mesure, zero (pas de division par zero).
        assertEquals(0f, DaySwipeState().progress)
    }

    @Test
    fun `la progression est la part de la largeur parcourue`() = runTest {
        // La progression suit le deplacement.
        val etat = DaySwipeState().apply { width = 400f }

        etat.offset.snapTo(-200f)
        assertEquals(0.5f, etat.progress)

        etat.offset.snapTo(100f)
        assertEquals(0.25f, etat.progress)
    }

    @Test
    fun `la progression ne depasse pas un`() = runTest {
        // Bornee a 1 : une opacite negative effacerait le titre pour de bon.
        val etat = DaySwipeState().apply { width = 100f }

        etat.offset.snapTo(-250f)
        assertEquals(1f, etat.progress)
    }

    private companion object {
        val JOUR: LocalDate = LocalDate.of(2026, 3, 15)
    }
}
