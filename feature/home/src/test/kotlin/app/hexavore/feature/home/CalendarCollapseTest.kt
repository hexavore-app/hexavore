package app.hexavore.feature.home

import androidx.compose.ui.geometry.Offset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Ce qu'un défilement cède au repli du calendrier. La portée du geste (pas sur le mois
 * déplié) tient à la disposition et ne se teste pas ici.
 */
class CalendarCollapseTest {
    @Test
    fun `deplie, un doigt qui monte est consomme par le repli`() {
        // Le delta est consomme.
        val doigt = Offset(0f, -30f)

        assertEquals(doigt, collapsingDelta(expanded = true, available = doigt))
    }

    @Test
    fun `deplie, un doigt qui descend ne replie rien`() {
        // Un doigt qui descend ne replie pas.
        assertEquals(Offset.Zero, collapsingDelta(expanded = true, available = Offset(0f, 30f)))
    }

    @Test
    fun `replie, aucun geste ne consomme quoi que ce soit`() {
        // Il n'y a rien a fermer, et manger le delta ferait une page qui ne defile pas.
        assertEquals(Offset.Zero, collapsingDelta(expanded = false, available = Offset(0f, -30f)))
        assertEquals(Offset.Zero, collapsingDelta(expanded = false, available = Offset(0f, 30f)))
    }

    @Test
    fun `un geste horizontal ne replie rien`() {
        // C'est le bandeau qui change de semaine.
        assertEquals(Offset.Zero, collapsingDelta(expanded = true, available = Offset(-40f, 0f)))
    }

    @Test
    fun `un geste immobile ne replie rien`() {
        // Le cas limite du precedent : un `y` a zero n'est pas un doigt qui monte.
        assertEquals(Offset.Zero, collapsingDelta(expanded = true, available = Offset.Zero))
    }

    @Test
    fun `en haut de page, la traction s accumule`() {
        // La traction s'accumule d'un evenement a l'autre.
        val premier =
            pulledBy(previous = 0f, expanded = false, atTop = true, available = Offset(0f, 20f), byUser = true)

        assertEquals(20f, premier)
        assertEquals(
            50f,
            pulledBy(premier, expanded = false, atTop = true, available = Offset(0f, 30f), byUser = true),
        )
    }

    @Test
    fun `un defilement lance qui bute en haut n accumule rien`() {
        // Un elan qui bute en haut n'est pas une traction.
        assertEquals(
            0f,
            pulledBy(previous = 40f, expanded = false, atTop = true, available = Offset(0f, 30f), byUser = false),
        )
    }

    @Test
    fun `deplie, il n y a plus rien a tirer`() {
        assertEquals(
            0f,
            pulledBy(previous = 40f, expanded = true, atTop = true, available = Offset(0f, 30f), byUser = true),
        )
    }

    @Test
    fun `un doigt qui remonte efface la traction`() {
        // Repartir vers le haut remet a zero.
        assertEquals(
            0f,
            pulledBy(previous = 40f, expanded = false, atTop = true, available = Offset(0f, -10f), byUser = true),
        )
    }

    @Test
    fun `au milieu de la page, la traction ne commence pas`() {
        // Pas en haut de page : rien ne s'accumule.
        assertEquals(
            0f,
            pulledBy(previous = 0f, expanded = false, atTop = false, available = Offset(0f, 30f), byUser = true),
        )
    }
}
