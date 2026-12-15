package app.hexavore.core.designsystem.component

import app.hexavore.domain.progress.Level
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

/** La jauge de niveau : ses tronçons, son glissé, ses étincelles et son éclat. */
class LevelGaugeTest {
    private val seuil = Level.thresholdOf(13)

    @Test
    fun `dans un meme niveau, la jauge avance d une traite`() {
        assertEquals(listOf(1180f..1190f), levelLegs(from = 1180, to = 1190))
    }

    @Test
    fun `quand un niveau passe, la jauge se remplit, puis repart du seuil`() {
        val legs = levelLegs(from = seuil - 5, to = seuil + 20)

        assertEquals(2, legs.size)
        assertTrue(levelFraction(legs.first().endInclusive) > 0.999f, "plein avant l'eclat")
        assertEquals(seuil.toFloat(), legs.last().start)
        assertEquals(0f, levelFraction(legs.last().start), "vide au seuil")
    }

    @Test
    fun `plusieurs niveaux d un coup n eclatent qu une fois, au dernier seuil`() {
        val legs = levelLegs(from = Level.thresholdOf(3) + 10, to = seuil + 20)

        assertEquals(2, legs.size)
        assertEquals(seuil.toFloat(), legs.last().start)
    }

    @Test
    fun `la jauge glisse entre deux points, au lieu de sauter`() {
        val avant = levelFraction(seuil + 10f)
        val milieu = levelFraction(seuil + 10.5f)
        val apres = levelFraction(seuil + 11f)

        assertTrue(milieu > avant && milieu < apres, "$avant < $milieu < $apres")
        assertEquals(Level.of(seuil + 10).fraction, avant, 1e-6f)
    }

    @Test
    fun `chaque etincelle nait a la pointe, s ecarte et s eteint`() {
        val premiere = GaugeSparks.at(index = 0, t = 0f, from = 0.2f, to = 0.6f)
        assertNotNull(premiere)
        assertEquals(0.2f, premiere!!.turn, "nee la ou part la jauge")
        assertTrue(abs(premiere.spread) <= 0.125f, "dans l eventail")
        assertEquals(0f, premiere.travel)

        val derniere = GaugeSparks.COUNT - 1
        assertNull(GaugeSparks.at(derniere, t = 0.1f, from = 0.2f, to = 0.6f), "pas encore nee")
        val tardive = GaugeSparks.at(derniere, t = 0.75f, from = 0.2f, to = 0.6f)!!.turn
        assertTrue(tardive > 0.55f && tardive <= 0.6f, "nee pres de la fin de la jauge : $tardive")
        assertNull(GaugeSparks.at(0, t = 1f, from = 0.2f, to = 0.6f), "eteinte a la fin du troncon")
    }

    @Test
    fun `l eclat gonfle la jauge puis le rend a sa taille`() {
        assertEquals(1f, GaugeSparks.burstScale(0f))
        assertTrue(GaugeSparks.burstScale(0.5f) > 1.2f)
        assertEquals(1f, GaugeSparks.burstScale(1f), 1e-6f)
    }
}
