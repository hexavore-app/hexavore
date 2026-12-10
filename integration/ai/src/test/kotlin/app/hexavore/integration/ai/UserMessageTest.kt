package app.hexavore.integration.ai

import app.hexavore.domain.ai.Correction
import app.hexavore.domain.ai.ProposedLine
import app.hexavore.domain.ai.RecognitionInput
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Le message envoyé au modèle. Une première analyse ne change pas ; une reprise ajoute la
 * proposition et la précision, après ce qui était déjà écrit.
 */
class UserMessageTest {
    private val correction = Correction(
        lines = listOf(ProposedLine("riz", 300.0, "g"), ProposedLine("sauce", null, "g")),
        request = "c'etait du riz complet",
    )

    @Test
    fun `une phrase seule part telle quelle`() {
        assertEquals("un bol de riz", RecognitionInput.Text("un bol de riz").userText())
    }

    @Test
    fun `une reprise garde la phrase en tete, puis la proposition et la precision`() {
        val texte = RecognitionInput.Text("un bol de riz", correction).userText()

        assertTrue(texte.startsWith("un bol de riz\n\n"), texte)
        assertTrue(texte.indexOf("riz, 300 g") < texte.indexOf("c'etait du riz complet"), texte)
    }

    @Test
    fun `une quantite entiere s ecrit sans decimale, une absente ne s ecrit pas`() {
        val texte = correction.text()

        assertTrue("- riz, 300 g" in texte, texte)
        assertTrue("- sauce\n" in texte, texte)
    }

    @Test
    fun `une photo porte sa precision puis la reprise`() {
        val texte = RecognitionInput.Photo(
            byteArrayOf(1),
            note = "assiette de 24 cm",
            correction = correction,
        ).userText()

        assertTrue(texte.indexOf("assiette de 24 cm") < texte.indexOf("c'etait du riz complet"), texte)
    }

    @Test
    fun `une reprise sans phrase ne commence pas par une ligne vide`() {
        val texte = RecognitionInput.Text("", correction).userText()

        assertTrue(texte.startsWith(correction.text()), texte)
    }
}
