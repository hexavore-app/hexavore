package app.hexavore.integration.openfoodfacts

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

/** Des écritures de `serving_size` relevées dans la base. */
class ServingTest {
    @ParameterizedTest
    @CsvSource(
        "30 g|30.0",
        "30g|30.0",
        "1.5 kg|1500.0",
        "250 ml|250.0",
        "250ML|250.0",
        "33 cl|330.0",
        "2 dl|200.0",
        "1 l|1000.0",
        "12,5 g|12.5",
        delimiter = '|',
    )
    fun `une mesure ecrite se lit en grammes`(text: String, expected: Double) {
        assertEquals(expected, servingOf(text)?.grams)
    }

    @ParameterizedTest
    @CsvSource("30 g|false", "1.5 kg|false", "250 ml|true", "33 cl|true", "1 l|true", "2 dl|true", delimiter = '|')
    fun `l unite dit si le produit est une boisson`(text: String, liquid: Boolean) {
        // Le volume se lit.
        assertEquals(liquid, servingOf(text)?.liquid)
    }

    @Test
    fun `la premiere mesure trouvee gagne, pas le premier nombre`() {
        // La premiere mesure, pas le premier nombre.
        assertEquals(200.0, servingOf("1 verre (200 ml)")?.grams)
    }

    @Test
    fun `une portion decrite en toutes lettres ne rend rien`() {
        // Rien de reconnaissable : `null`, pas de chiffre devine.
        assertNull(servingOf("2 biscuits"))
        assertNull(servingOf("une portion"))
    }

    @Test
    fun `une portion nulle ne compte pas`() {
        // Une portion nulle est rejetee.
        assertNull(servingOf("0 g"))
    }

    @Test
    fun `un champ absent ou vide ne rend rien`() {
        assertNull(servingOf(null))
        assertNull(servingOf(""))
    }
}
