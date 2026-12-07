package app.hexavore.domain.ai

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Ce que l'énumération promet aux écrans, et qui casse en silence : une console par
 * fournisseur proposé, un seul recommandé, des adresses valides.
 */
class AiProviderTest {
    @Test
    fun `tout fournisseur propose dit ou prendre une cle`() {
        // Sans console, l'aide ne s'affiche pas et le champ reste nu.
        AiProvider.entries
            .filter { it.status == ProviderStatus.READY }
            .forEach { assertTrue(it.consoleUrl.isNotBlank(), "${it.displayName} ne dit pas ou prendre une cle") }
    }

    @Test
    fun `une console est une adresse et non un texte`() {
        AiProvider.entries
            .filter { it.consoleUrl.isNotEmpty() }
            .forEach { assertTrue(it.consoleUrl.startsWith("https://"), "${it.displayName} : ${it.consoleUrl}") }
    }

    @Test
    fun `un seul fournisseur est recommande`() {
        assertEquals(1, AiProvider.entries.count { it.recommended })
    }

    @Test
    fun `le recommande est propose`() {
        // Une etoile sur une carte qui ne se deplie pas serait le pire des deux.
        val recommande = AiProvider.entries.single { it.recommended }

        assertEquals(ProviderStatus.READY, recommande.status)
    }

    @Test
    fun `le recommande est gratuit, et c est Gemini que les invitations nomment`() {
        // L'accueil et le tour nomment Gemini et « gratuit » : en changer impose de
        // reecrire ces textes.
        val recommande = AiProvider.entries.single { it.recommended }

        assertEquals(AiProvider.GEMINI, recommande)
        assertTrue(recommande.free, "l'invitation promet une IA gratuite")
    }

    @Test
    fun `le relais generique ne pretend pas avoir de console`() {
        // On ne sait pas quel service il designe.
        assertEquals("", AiProvider.COMPATIBLE.consoleUrl)
    }
}
