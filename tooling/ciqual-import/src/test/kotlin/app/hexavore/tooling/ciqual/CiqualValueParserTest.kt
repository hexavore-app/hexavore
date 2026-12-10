package app.hexavore.tooling.ciqual

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

/**
 * Chaque écriture CIQUAL a son cas. Le dernier bloc, les écritures inconnues, porte la
 * garantie.
 */
class CiqualValueParserTest {
    @ParameterizedTest
    @CsvSource("12,5|12.5", "0,0|0.0", "1140|1140.0", "37,5|37.5", delimiter = '|')
    fun `la virgule est le separateur decimal`(raw: String, expected: Double) {
        assertEquals(expected, known(raw))
    }

    @Test
    fun `des traces valent zero, parce que c est une mesure`() {
        // « traces » vaut zero.
        assertEquals(0.0, known("traces"))
    }

    @ParameterizedTest
    @CsvSource("< 0,5|0.25", "< 0,01|0.005", "< 20|10.0", "< 700|350.0", "<0,1|0.05", delimiter = '|')
    fun `une majoration vaut le milieu de son intervalle`(raw: String, expected: Double) {
        // Tout seuil de `<`.
        assertEquals(expected, known(raw))
    }

    @ParameterizedTest
    @ValueSource(strings = ["-", "NC", "nc", "", "   "])
    fun `un inconnu reste inconnu, et jamais zero`(raw: String) {
        assertEquals(CiqualValue.Unknown, CiqualValueParser.parse(raw))
    }

    @Test
    fun `une valeur absente est inconnue`() {
        assertEquals(CiqualValue.Unknown, CiqualValueParser.parse(null))
    }

    @ParameterizedTest
    @ValueSource(strings = ["environ 12", "12 g", "1 140", "> 5", "12,5,3", "n/a", "~3"])
    fun `une ecriture inconnue n est ni zero ni inconnue`(raw: String) {
        // Inconnue n'est ni zero ni absente : elle arrete l'import.
        val value = CiqualValueParser.parse(raw)

        assertInstanceOf(CiqualValue.Unrecognised::class.java, value)
        assertEquals(raw, (value as CiqualValue.Unrecognised).raw)
    }

    @Test
    fun `une majoration illisible est une ecriture inconnue`() {
        assertInstanceOf(CiqualValue.Unrecognised::class.java, CiqualValueParser.parse("< beaucoup"))
    }

    @Test
    fun `les espaces autour d une valeur sont ceux du XML`() {
        // Les espaces autour d'une valeur sont de la mise en forme.
        assertEquals(1140.0, known(" 1140 "))
    }

    private fun known(raw: String): Double {
        val value = CiqualValueParser.parse(raw)
        assertInstanceOf(CiqualValue.Known::class.java, value, "attendu une valeur connue pour [$raw]")
        return (value as CiqualValue.Known).amount
    }
}
