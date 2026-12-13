package app.hexavore.domain.opening

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Quelles pages la girouette tourne, selon la version vue et l'installée. */
internal class NoveltyTest {
    private val premiere = Novelty.entries.minOf(Novelty::version)
    private val derniere = Novelty.entries.maxOf(Novelty::version)

    @Test
    fun `rien quand la version vue est l installee`() {
        assertTrue(Novelty.between(derniere, derniere).isEmpty())
    }

    @Test
    fun `des versions sautees montrent toutes leurs pages, des plus anciennes aux plus recentes`() {
        val pages = Novelty.between(premiere - 1, derniere)

        assertEquals(Novelty.entries.toList(), pages)
        assertEquals(pages.sortedBy(Novelty::version), pages)
    }

    @Test
    fun `une nouveaute ecrite pour une version a venir attend qu elle soit installee`() {
        assertTrue(Novelty.between(premiere - 1, premiere - 1).isEmpty())
    }

    @Test
    fun `les reglages remontrent la derniere version qui a des nouveautes`() {
        assertEquals(Novelty.entries.filter { it.version == derniere }, Novelty.latest())
    }
}
