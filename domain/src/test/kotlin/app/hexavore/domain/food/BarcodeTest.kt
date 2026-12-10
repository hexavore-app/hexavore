package app.hexavore.domain.food

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** Deux lectures du même produit donnent la même clé : le cache en dépend. */
class BarcodeTest {
    // Codes reels : Nutella 400 g en EAN-13, et l'exemple canonique de la norme UPC-A.
    private val nutella = "3017620422003"
    private val upcA = "012345678905"

    @Test
    fun `un EAN-13 valide est retenu tel quel`() {
        assertEquals(nutella, Barcode.of(nutella)?.value)
    }

    @Test
    fun `un UPC-A devient le meme code en EAN-13, avec un zero devant`() {
        assertEquals("0$upcA", Barcode.of(upcA)?.value)
    }

    @Test
    fun `un EAN-8 valide reste a huit chiffres`() {
        // L'exemple canonique EAN-8 : la cle se calcule depuis la droite.
        assertEquals("96385074", Barcode.of("96385074")?.value)
    }

    @Test
    fun `les espaces autour du code ne comptent pas`() {
        assertEquals(nutella, Barcode.of("  $nutella  ")?.value)
    }

    @Test
    fun `une cle de controle fausse est refusee`() {
        // Seul le dernier chiffre change : tout le reste est le code du Nutella.
        assertNull(Barcode.of("3017620422004"))
    }

    @Test
    fun `un UPC-A a la cle fausse est refuse une fois complete`() {
        // Verifie apres l'ajout du zero, sinon un code faux deviendrait valide.
        assertNull(Barcode.of("012345678904"))
    }

    @Test
    fun `une longueur qu'aucune symbologie alimentaire n'utilise est refusee`() {
        // Onze chiffres : un code de rayonnage ou de balance.
        assertNull(Barcode.of("01234567890"))
    }

    @Test
    fun `un code qui n'est pas fait de chiffres est refuse`() {
        assertNull(Barcode.of("301762042200A"))
        assertNull(Barcode.of(""))
    }

    @Test
    fun `un UPC-A et son ecriture EAN-13 sont le meme code`() {
        // Sans forme canonique, deux fiches pour un produit et un second scan hors ligne en
        // echec.
        assertEquals(Barcode.of("0$upcA"), Barcode.of(upcA))
    }
}
