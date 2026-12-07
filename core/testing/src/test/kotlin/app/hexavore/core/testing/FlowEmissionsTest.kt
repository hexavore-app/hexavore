package app.hexavore.core.testing

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** `firstAfter`, vérifié : un flux qui ne ré-émet pas doit faire échouer l'attente. */
class FlowEmissionsTest {
    @Test
    fun `rend la valeur emise apres l ecriture`() = runBlocking {
        val flux = MutableStateFlow("avant")

        val apres = flux.firstAfter(write = { flux.value = "apres" }, matching = { it == "apres" })

        assertEquals("apres", apres)
    }

    @Test
    fun `echoue quand le flux ne re-emet pas`() {
        val fige = flowOf("unique")

        val echec = assertThrows(IllegalStateException::class.java) {
            runBlocking {
                fige.firstAfter(write = { }, matching = { true }, timeoutMillis = DELAI_COURT)
            }
        }

        assertTrue(
            echec.message.orEmpty().contains("lecture unique"),
            "le message doit nommer la cause probable, pas seulement l expiration",
        )
    }

    @Test
    fun `ignore les emissions intermediaires qui ne conviennent pas`() {
        // Seul l'etat stable compte, pas le nombre d'invalidations.
        val flux = MutableStateFlow(0)

        val apres = runBlocking {
            flux.firstAfter(
                write = {
                    flux.value = 1
                    flux.value = 2
                    flux.value = 3
                },
                matching = { it == 3 },
            )
        }

        assertEquals(3, apres)
    }

    private companion object {
        /** Assez court pour que l'echec attendu ne fasse pas attendre cinq secondes. */
        const val DELAI_COURT = 200L
    }
}
