package app.hexavore.feature.progress

import androidx.compose.ui.geometry.Offset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Les étincelles d'une récompense : du bouton à l'anneau, l'une après l'autre. */
internal class ClaimFlightTest {
    private val bouton = Offset(300f, 900f)
    private val anneau = Offset(80f, 200f)

    @Test
    fun `la premiere part du bouton, et chacune arrive a l anneau`() {
        assertEquals(bouton, ClaimFlight.at(index = 0, t = 0f, from = bouton, to = anneau)!!.at)
        repeat(ClaimFlight.COUNT) { index ->
            val arrivee = (0..1000).map { it / 1000f }.mapNotNull { ClaimFlight.at(index, it, bouton, anneau) }.last()
            assertTrue((arrivee.at - anneau).getDistance() < 1f, "l etincelle $index finit a l anneau : ${arrivee.at}")
        }
    }

    @Test
    fun `elles partent l une apres l autre et s eteignent a la fin du vol`() {
        val derniere = ClaimFlight.COUNT - 1
        assertNull(ClaimFlight.at(derniere, t = 0.1f, from = bouton, to = anneau), "pas encore partie")
        assertNotNull(ClaimFlight.at(derniere, t = 0.9f, from = bouton, to = anneau))
        assertNull(ClaimFlight.at(0, t = 1f, from = bouton, to = anneau), "la premiere est deja arrivee")
    }

    @Test
    fun `elles courbent, et pas toutes du meme cote`() {
        // A mi-vol, l'ecart a la ligne droite n'est pas nul, et pas le meme pour toutes.
        val ecarts = (0 until ClaimFlight.COUNT).map { index ->
            val milieu = (0..1000).map { it / 1000f }.mapNotNull { ClaimFlight.at(index, it, bouton, anneau) }
            val spark = milieu[milieu.size / 2].at
            val droite = anneau - bouton
            ((spark.x - bouton.x) * droite.y - (spark.y - bouton.y) * droite.x) / droite.getDistance()
        }
        assertTrue(ecarts.all { kotlin.math.abs(it) > 1f }, "$ecarts")
        assertTrue(ecarts.distinct().size > 1, "$ecarts")
    }
}
