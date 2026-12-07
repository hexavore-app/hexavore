package app.hexavore.core.designsystem.component

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Ce que les champs laissent entrer. */
class DraftTextFieldTest {
    @Test
    fun `un champ numerique accepte un separateur, pas deux`() {
        // Un seul separateur decimal.
        assertTrue("12".isNumberField())
        assertTrue("12,5".isNumberField())
        assertTrue("12.5".isNumberField())
        assertTrue("".isNumberField(), "un champ vide se saisit forcement en passant")
        assertFalse("12,5,3".isNumberField())
        assertFalse("12a".isNumberField())
        assertFalse("-5".isNumberField(), "une quantite negative n'a pas de sens dans un journal")
    }

    @Test
    fun `un champ d une ligne refuse un retour a la ligne`() {
        // Pas de retour a la ligne, meme dans un champ qui en montre deux.
        assertTrue("Riz blanc, cuit".isSingleLine())
        assertTrue("".isSingleLine())
        assertFalse("Riz blanc,\ncuit".isSingleLine())
        assertFalse("\n".isSingleLine())
    }
}
