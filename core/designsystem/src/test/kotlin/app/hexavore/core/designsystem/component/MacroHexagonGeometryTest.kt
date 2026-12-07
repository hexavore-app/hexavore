package app.hexavore.core.designsystem.component

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.cos

/**
 * La figure et ses six lettres tiennent dans leur zone : les lettres se mesurent depuis les
 * arêtes, à `√3/2` du rayon.
 */
class MacroHexagonGeometryTest {
    @Test
    fun `la lettre du haut tient entiere dans la zone`() {
        val place = hexagonFit(width = WIDTH, height = HEIGHT, labelExtent = EXTENT, glow = GLOW, gap = GAP)

        // Le bord superieur de la lettre du haut tient dans la zone.
        assertTrue(
            place.labelRadius + EXTENT <= HEIGHT / 2f,
            "la lettre du haut deborde de ${place.labelRadius + EXTENT - HEIGHT / 2f} px",
        )
    }

    @Test
    fun `les lettres obliques et la lueur tiennent en largeur`() {
        val place = hexagonFit(width = WIDTH, height = HEIGHT, labelExtent = EXTENT, glow = GLOW, gap = GAP)

        // Les quatre lettres obliques sont a trente degres de l'horizontale.
        val bordDeLaLettre = place.labelRadius * cos(Math.toRadians(HALF_SECTOR.toDouble())).toFloat() + EXTENT
        assertTrue(bordDeLaLettre <= WIDTH / 2f, "une lettre oblique deborde de ${bordDeLaLettre - WIDTH / 2f} px")

        // Les deux sommets lateraux, eux, sont a `radius`, et leur lueur deborde.
        assertTrue(place.radius + GLOW <= WIDTH / 2f, "la lueur d'un sommet deborde")
    }

    @Test
    fun `la lettre se pose au-dela de l arete, pas du sommet`() {
        val place = hexagonFit(width = WIDTH, height = HEIGHT, labelExtent = EXTENT, glow = GLOW, gap = GAP)

        // L'intervalle se compte depuis l'arete.
        val arete = place.radius * APOTHEM_RATIO
        assertEquals(GLOW + GAP + EXTENT, place.labelRadius - arete, TOLERANCE)
    }

    @Test
    fun `une zone large est bornee par la lettre du haut`() {
        // Le rayon remplit exactement la place.
        val place = hexagonFit(width = WIDTH * 4f, height = HEIGHT, labelExtent = EXTENT, glow = GLOW, gap = GAP)

        assertEquals(HEIGHT / 2f, place.labelRadius + EXTENT, TOLERANCE)
    }

    @Test
    fun `une zone haute est bornee par la lueur des sommets`() {
        // C'est la lueur des sommets qui touche le bord.
        val place = hexagonFit(width = WIDTH, height = WIDTH * 10f, labelExtent = EXTENT, glow = GLOW, gap = GAP)

        assertEquals(WIDTH / 2f, place.radius + GLOW, TOLERANCE)
    }

    @Test
    fun `une zone haute et etroite est bornee par les lettres obliques`() {
        // Des lettres grandes butent avant la lueur : trois contraintes distinctes.
        val place = hexagonFit(width = 400f, height = 4000f, labelExtent = 30f, glow = 20f, gap = 10f)

        val bordDeLaLettre = place.labelRadius * cos(Math.toRadians(HALF_SECTOR.toDouble())).toFloat() + 30f
        assertEquals(200f, bordDeLaLettre, TOLERANCE)
        assertTrue(place.radius + 20f < 200f, "la lueur des sommets ne touche pas le bord, elle a de la place")
    }

    @Test
    fun `une zone minuscule ne rend pas un rayon negatif`() {
        // Jamais de rayon negatif.
        val place = hexagonFit(width = 10f, height = 10f, labelExtent = EXTENT, glow = GLOW, gap = GAP)

        assertEquals(0f, place.radius, TOLERANCE)
    }

    private companion object {
        /** Une largeur d'ecran ordinaire en pixels, marges de l'ecran deduites. */
        const val WIDTH = 984f
        const val HEIGHT = WIDTH * APOTHEM_RATIO
        const val EXTENT = 36f
        const val GLOW = 36f
        const val GAP = 18f
        const val TOLERANCE = 0.01f
    }
}
