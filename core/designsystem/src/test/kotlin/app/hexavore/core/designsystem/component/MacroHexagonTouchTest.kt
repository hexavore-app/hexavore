package app.hexavore.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import app.hexavore.domain.nutrition.Macro
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Ce qu'un doigt désigne sur la figure, et où se pose la bulle : un appui désigne la macro
 * visée, et la bulle ne recouvre pas ce qu'elle explique.
 */
class MacroHexagonTouchTest {
    @Test
    fun `le haut designe les calories, le bas les glucides`() {
        // Calories en haut, puis sens horaire.
        assertEquals(Macro.CALORIES, macroAt(Offset(100f, 40f), CENTRE, REACH))
        assertEquals(Macro.CARBS, macroAt(Offset(100f, 160f), CENTRE, REACH))
    }

    @Test
    fun `les quatre obliques se distinguent`() {
        assertEquals(Macro.PROTEIN, macroAt(pointAt(CENTRE, 40f, 30f), CENTRE, REACH))
        assertEquals(Macro.FIBER, macroAt(pointAt(CENTRE, 40f, 330f), CENTRE, REACH))
        assertEquals(Macro.FAT, macroAt(pointAt(CENTRE, 40f, 150f), CENTRE, REACH))
        assertEquals(Macro.SUGARS, macroAt(pointAt(CENTRE, 40f, 210f), CENTRE, REACH))
    }

    @Test
    fun `la frontiere entre deux quartiers ne laisse pas de trou`() {
        // Chaque cote d'une frontiere appartient a un voisin.
        assertEquals(Macro.CALORIES, macroAt(pointAt(CENTRE, 40f, 61f), CENTRE, REACH))
        assertEquals(Macro.PROTEIN, macroAt(pointAt(CENTRE, 40f, 59f), CENTRE, REACH))
    }

    @Test
    fun `au-dela de la portee, l appui ne designe personne`() {
        // Au-dela, un appui ferme.
        assertNull(macroAt(pointAt(CENTRE, REACH + 1f, 90f), CENTRE, REACH))
    }

    @Test
    fun `la lettre appartient a sa macro`() {
        // Viser la lettre designe la macro.
        val lettre = pointAt(CENTRE, REACH * 0.95f, 330f)

        assertEquals(Macro.FIBER, macroAt(lettre, CENTRE, REACH))
    }

    @Test
    fun `un appui au centre designe quelqu un`() {
        // Le centre repond quelque chose.
        assertTrue(macroAt(CENTRE, CENTRE, REACH) != null)
    }

    @Test
    fun `le point vise est dans le quartier, du bon cote du centre`() {
        // L'ancre est dans la figure, du cote de sa macro.
        val figure = Rect(0f, 0f, 200f, 173f)

        assertTrue(figure.macroAnchor(Macro.CALORIES).y < figure.center.y, "les calories sont en haut")
        assertTrue(figure.macroAnchor(Macro.CARBS).y > figure.center.y, "les glucides sont en bas")
        assertTrue(figure.contains(figure.macroAnchor(Macro.PROTEIN)), "le point vise sort de la figure")
    }

    @Test
    fun `la bulle se pose sous la figure`() {
        // La bulle se pose sous la figure.
        val spot = bubbleSpot(CENTRE.x, BAS, BULLE, ZONE, MARGE, POINTE)

        assertEquals((BAS + MARGE).toInt(), spot.offset.y)
    }

    @Test
    fun `la bulle se centre sur le quartier quand elle a la place`() {
        val spot = bubbleSpot(CENTRE.x, BAS, BULLE, ZONE, MARGE, POINTE)

        assertEquals((CENTRE.x - BULLE.width / 2f).toInt(), spot.offset.x)
    }

    @Test
    fun `la bulle ne sort pas du conteneur en largeur`() {
        // Au bord, le corps s'arrete.
        val spot = bubbleSpot(ZONE.width - 2f, BAS, BULLE, ZONE, MARGE, POINTE)

        assertTrue(spot.offset.x >= 0, "la bulle sort a gauche")
        assertTrue(spot.offset.x + BULLE.width <= ZONE.width, "la bulle sort a droite")
    }

    @Test
    fun `une figure basse ne pousse pas la bulle hors du conteneur`() {
        // Une bulle haute remonte jusqu'a tenir, entiere.
        val spot = bubbleSpot(CENTRE.x, ZONE.height - 10f, BULLE, ZONE, MARGE, POINTE)

        assertEquals(ZONE.height - BULLE.height, spot.offset.y)
    }

    @Test
    fun `la pointe continue de designer quand le corps bute`() {
        // Corps et pointe se desolidarisent quand le corps bute.
        val spot = bubbleSpot(170f, BAS, BULLE, ZONE, MARGE, POINTE)

        assertEquals(ZONE.width - BULLE.width, spot.offset.x, "le corps devait buter sur le bord droit")
        assertEquals((170f - spot.offset.x).toInt(), spot.tailX)
        assertTrue(spot.tailX != BULLE.width / 2, "une pointe restee au milieu ne designe plus rien")
    }

    @Test
    fun `la pointe reste dans la bulle, loin des angles`() {
        // La pointe reste dans la bulle, hors des angles.
        val spot = bubbleSpot(0f, BAS, BULLE, ZONE, MARGE, POINTE)

        assertTrue(spot.tailX >= POINTE, "la pointe touche l angle gauche")
        assertTrue(spot.tailX <= BULLE.width - POINTE, "la pointe touche l angle droit")
    }

    @Test
    fun `une bulle plus grande que la zone reste posee a l origine`() {
        // Trop grande : rognee en bas plutot que placee hors de l'ecran.
        val enorme = IntSize(ZONE.width + 100, ZONE.height + 100)
        val spot = bubbleSpot(CENTRE.x, BAS, enorme, ZONE, MARGE, POINTE)

        assertEquals(0, spot.offset.x)
        assertEquals(0, spot.offset.y)
    }

    private companion object {
        val CENTRE = Offset(100f, 100f)
        const val REACH = 90f

        val ZONE = IntSize(200, 400)

        /** Le bas de la figure : c'est sous lui que la bulle se pose. */
        const val BAS = 100f
        val BULLE = IntSize(120, 60)
        const val MARGE = 8
        const val POINTE = 16
    }
}
