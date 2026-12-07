package app.hexavore.integration.scanner

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** L'anti-rebond, la partie du scanner éprouvable sans caméra. */
class SteadyBarcodeTest {
    private val nutella = "3017620422003"
    private val cola = "5449000000996"

    @Test
    fun `deux lectures identiques rendent le code`() {
        val steady = SteadyBarcode()

        assertNull(steady.read(nutella))
        assertEquals(nutella, steady.read(nutella)?.value)
    }

    @Test
    fun `deux lectures differentes ne rendent rien`() {
        // Le cadre a bouge entre deux images, ou deux paquets sont dans le champ.
        val steady = SteadyBarcode()

        steady.read(nutella)

        assertNull(steady.read(cola))
    }

    @Test
    fun `deux codes valides separes par une lecture fausse ne sont pas consecutifs`() {
        // Une lecture refusee casse l'accord.
        val steady = SteadyBarcode()

        steady.read(nutella)
        steady.read("3017620422004")

        assertNull(steady.read(nutella))
    }

    @Test
    fun `une lecture illisible ne rend jamais rien, meme repetee`() {
        val steady = SteadyBarcode()

        steady.read("pas un code")

        assertNull(steady.read("pas un code"))
    }

    @Test
    fun `apres une confirmation, la rafale s arrete`() {
        // Un seul resultat par scan.
        val steady = SteadyBarcode()
        steady.read(nutella)
        steady.read(nutella)

        assertNull(steady.read(nutella))
        assertNull(steady.read(nutella))
    }

    @Test
    fun `apres une reprise, il faut de nouveau deux lectures`() {
        // La reprise efface la memoire.
        val steady = SteadyBarcode()
        steady.read(nutella)
        steady.read(nutella)

        steady.resume()

        assertNull(steady.read(nutella))
        assertEquals(nutella, steady.read(nutella)?.value)
    }

    @Test
    fun `un UPC-A et son ecriture EAN-13 se confirment l un l autre`() {
        // Deux ecritures du meme code s'accordent.
        val steady = SteadyBarcode()

        steady.read("012345678905")

        assertEquals("0012345678905", steady.read("0012345678905")?.value)
    }
}
