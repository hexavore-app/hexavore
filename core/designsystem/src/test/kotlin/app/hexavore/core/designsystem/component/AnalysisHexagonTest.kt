package app.hexavore.core.designsystem.component

import app.hexavore.domain.nutrition.Macro
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** L'attente : un quartier à la fois grandit, dans l'ordre du contour, puis se resserre. */
class AnalysisHexagonTest {
    @Test
    fun `les six quartiers passent chacun une fois par tour`() {
        assertEquals(Macro.entries.toSet(), AnalysisLight.order().toSet())
    }

    @Test
    fun `le quartier du pas en cours est a pleine taille, il part du plus petit`() {
        assertEquals(1f, AnalysisLight.sizeAt(turn = 3f, index = 2))
        assertEquals(0.55f, AnalysisLight.sizeAt(turn = 2f, index = 2), 1e-4f)
    }

    @Test
    fun `les tailles restent entre le plus petit et la pleine taille`() {
        for (index in 0 until AnalysisLight.QUARTERS) {
            for (step in 0..60) {
                val size = AnalysisLight.sizeAt(turn = step / 10f, index = index)
                assertTrue(size in 0.549f..1f, "taille $size au pas $step pour le quartier $index")
            }
        }
    }

    @Test
    fun `le tour boucle sans saut`() {
        assertEquals(AnalysisLight.sizeAt(0f, 0), AnalysisLight.sizeAt(5.999f, 0), 0.01f)
    }
}
