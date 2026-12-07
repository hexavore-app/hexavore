package app.hexavore.feature.weight

import app.hexavore.domain.usecase.TrendPoint
import app.hexavore.domain.usecase.WeightTrend
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * Les deux bouts sous la courbe : le poids écrit à côté d'une date est celui de cette date
 * (sur une descente, les bornes de l'axe annonçaient une hausse).
 */
class AxisEndsTest {
    @Test
    fun `une descente se lit comme une descente`() {
        val (premier, dernier) = descente().axisEnds()!!

        assertTrue(
            dernier.weightKg < premier.weightKg,
            "la courbe descend de 82,5 a 79,2 kg : les deux bouts doivent le dire",
        )
    }

    @Test
    fun `chaque bout porte le poids de sa propre date`() {
        val courbe = descente()

        val (premier, dernier) = courbe.axisEnds()!!

        assertEquals(courbe.points.first(), premier)
        assertEquals(courbe.points.last(), dernier)
    }

    @Test
    fun `les deux bouts sont de vraies pesees`() {
        val courbe = descente()

        val (premier, dernier) = courbe.axisEnds()!!

        assertTrue(premier in courbe.points, "le bout gauche doit etre une mesure du journal")
        assertTrue(dernier in courbe.points, "le bout droit doit etre une mesure du journal")
    }

    @Test
    fun `sans pesee, il n y a pas de bouts a ecrire`() {
        assertNull(WeightTrend(points = emptyList()).axisEnds())
    }

    private fun descente() = WeightTrend(
        points = listOf(
            TrendPoint(LUNDI, weightKg = 82.5, trendKg = 82.5),
            TrendPoint(LUNDI.plusDays(30), weightKg = 80.4, trendKg = 80.6),
            TrendPoint(LUNDI.plusDays(60), weightKg = 79.2, trendKg = 79.5),
        ),
    )

    private companion object {
        val LUNDI: LocalDate = LocalDate.of(2026, 7, 13)
    }
}
