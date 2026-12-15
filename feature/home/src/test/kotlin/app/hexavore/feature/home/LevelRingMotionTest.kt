package app.hexavore.feature.home

import app.hexavore.domain.progress.Level
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

/** L'anneau qui avance : ses tronçons, sa jauge entre deux points, ses étincelles. */
class LevelRingMotionTest {
    private val seuil = Level.thresholdOf(13)

    @Test
    fun `dans un meme niveau, l anneau avance d une traite`() {
        assertEquals(listOf(1180f..1190f), ringLegs(PointsGain(from = 1180, to = 1190)))
    }

    @Test
    fun `quand un niveau passe, l anneau se remplit, puis repart du seuil`() {
        val legs = ringLegs(PointsGain(from = seuil - 5, to = seuil + 20))

        assertEquals(2, legs.size)
        assertTrue(ringFraction(legs.first().endInclusive) > 0.999f, "plein avant l'eclat")
        assertEquals(seuil.toFloat(), legs.last().start)
        assertEquals(0f, ringFraction(legs.last().start), "vide au seuil")
    }

    @Test
    fun `plusieurs niveaux d un coup n eclatent qu une fois, au dernier seuil`() {
        val legs = ringLegs(PointsGain(from = Level.thresholdOf(3) + 10, to = seuil + 20))

        assertEquals(2, legs.size)
        assertEquals(seuil.toFloat(), legs.last().start)
    }

    @Test
    fun `la jauge glisse entre deux points, au lieu de sauter`() {
        val avant = ringFraction(seuil + 10f)
        val milieu = ringFraction(seuil + 10.5f)
        val apres = ringFraction(seuil + 11f)

        assertTrue(milieu > avant && milieu < apres, "$avant < $milieu < $apres")
        assertEquals(Level.of(seuil + 10).fraction, avant, 1e-6f)
    }

    @Test
    fun `chaque etincelle nait a la pointe, s ecarte et s eteint`() {
        val premiere = RingSparks.at(index = 0, t = 0f, from = 0.2f, to = 0.6f)
        assertNotNull(premiere)
        assertEquals(0.2f, premiere!!.turn, "nee la ou part la jauge")
        assertTrue(abs(premiere.spread) <= 0.125f, "dans l eventail")
        assertEquals(0f, premiere.travel)

        val derniere = RingSparks.COUNT - 1
        assertNull(RingSparks.at(derniere, t = 0.1f, from = 0.2f, to = 0.6f), "pas encore nee")
        val tardive = RingSparks.at(derniere, t = 0.75f, from = 0.2f, to = 0.6f)!!.turn
        assertTrue(tardive > 0.55f && tardive <= 0.6f, "nee pres de la fin de la jauge : $tardive")
        assertNull(RingSparks.at(0, t = 1f, from = 0.2f, to = 0.6f), "eteinte a la fin du troncon")
    }

    @Test
    fun `l eclat gonfle l anneau puis le rend a sa taille`() {
        assertEquals(1f, RingSparks.burstScale(0f))
        assertTrue(RingSparks.burstScale(0.5f) > 1.2f)
        assertEquals(1f, RingSparks.burstScale(1f), 1e-6f)
    }

    @Test
    fun `sans gain ni mouvement, l anneau montre la progression`() {
        val anneau = RingMotion()
        val repos = Level.of(seuil + 300)

        assertEquals(0.4f, anneau.fraction(rest = 0.4f, gain = null))
        assertEquals(repos, anneau.level(repos, gain = null))
    }

    @Test
    fun `un gain en attente montre encore le niveau d avant`() {
        val anneau = RingMotion()
        val gain = PointsGain(from = seuil - 5, to = seuil + 20)

        assertEquals(12, anneau.level(Level.of(gain.to), gain).number)
        assertEquals(ringFraction(gain.from.toFloat()), anneau.fraction(rest = 0f, gain = gain))
    }

    @Test
    fun `ce qui pousse reste fane tant que la reprise attend, puis suit son mouvement`() {
        val anneau = RingMotion()

        assertEquals(0f, anneau.vigour(PointsGain(from = 10, to = 40, regrew = true)))
        assertEquals(1f, anneau.vigour(PointsGain(from = 10, to = 40)))
        assertEquals(1f, anneau.vigour(null))
    }
}
