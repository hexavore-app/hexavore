package app.hexavore.core.designsystem.component

import app.hexavore.domain.nutrition.Macro
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** L'attente : un quartier à la fois, dans l'ordre du contour, avec une courte traîne. */
class AnalysisHexagonTest {
    @Test
    fun `les six quartiers passent chacun une fois par tour`() {
        assertEquals(Macro.entries.toSet(), AnalysisLight.order().toSet())
    }

    @Test
    fun `le quartier du pas en cours est plein, celui d avant s eteint, les autres dorment`() {
        assertEquals(1f, AnalysisLight.at(turn = 2f, index = 2))
        assertEquals(0.5f, AnalysisLight.at(turn = 3f, index = 2))
        assertEquals(0f, AnalysisLight.at(turn = 2f, index = 4))
    }

    @Test
    fun `le tour boucle sans saut`() {
        // Juste avant la fin du tour, le premier quartier est encore eteint ; au debut, plein.
        assertTrue(AnalysisLight.at(turn = 5.99f, index = 0) < 0.05f)
        assertEquals(1f, AnalysisLight.at(turn = 0f, index = 0))
    }
}
