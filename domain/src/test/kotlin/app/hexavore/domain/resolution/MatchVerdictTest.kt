package app.hexavore.domain.resolution

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Les deux bornes de la résolution : une confiance **égale** au seuil appartient au verdict
 * du haut.
 */
class MatchVerdictTest {
    @Test
    fun `une confiance egale au seuil appartient au verdict du haut`() {
        assertEquals(MatchVerdict.AUTOMATIC, verdictFor(0.75))
        assertEquals(MatchVerdict.REVIEW, verdictFor(0.40))
    }

    @Test
    fun `juste en dessous d un seuil, le verdict descend`() {
        assertEquals(MatchVerdict.REVIEW, verdictFor(0.7499))
        assertEquals(MatchVerdict.NONE, verdictFor(0.3999))
    }
}
