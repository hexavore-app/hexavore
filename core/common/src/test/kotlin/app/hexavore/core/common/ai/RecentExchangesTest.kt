package app.hexavore.core.common.ai

import app.hexavore.domain.ai.AiExchange
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant

/** Le journal garde le dernier échange, et lui seul, même mode de mise au point éteint. */
class RecentExchangesTest {
    @Test
    fun `le dernier echange reste joignable`() = runTest {
        val journal = RecentExchanges()

        journal.record(echange("premier"))
        journal.record(echange("second"))

        val gardes = journal.observe().first()
        assertEquals(1, gardes.size, "le signalement n'aurait rien a joindre")
        assertEquals("second", gardes.single().endpoint)
    }

    /** Rien ne s'accumule, même sur une analyse en plusieurs tours. */
    @Test
    fun `l historique ne s accumule pas`() = runTest {
        val journal = RecentExchanges()

        repeat(ASSEZ_D_APPELS) { journal.record(echange("appel $it")) }

        assertEquals(1, journal.observe().first().size)
    }

    @Test
    fun `vider le journal ne laisse rien`() = runTest {
        val journal = RecentExchanges()
        journal.record(echange("un"))

        journal.clear()

        assertEquals(emptyList<AiExchange>(), journal.observe().first())
    }

    private fun echange(endpoint: String) = AiExchange(
        at = Instant.EPOCH,
        endpoint = endpoint,
        status = 200,
        request = "{}",
        response = "{}",
    )

    private companion object {
        /** De quoi couvrir une boucle d'outillage entiere, et au-dela. */
        const val ASSEZ_D_APPELS = 25
    }
}
