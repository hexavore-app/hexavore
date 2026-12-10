package app.hexavore.domain.resolution

import app.hexavore.domain.language.ContentLanguage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * L'étape 1 de la résolution, au-delà de `SearchText` : les articles partent (une recherche
 * conjonctive ne rendrait rien avec eux), les pluriels restent (l'index les garde). Chaque
 * règle dans les deux langues, qui ont chacune leur table.
 */
class LabelNormalisationTest {
    @Test
    fun `le libelle passe par la normalisation de l index`() {
        assertEquals("jus d orange", normaliseLabel("Jus d'Orange", FR))
    }

    @Test
    fun `un article de tete part, parce qu une recherche conjonctive ne le pardonne pas`() {
        // La table de l'ANSES exige tous les termes.
        assertEquals("pain", normaliseLabel("du pain", FR))
        assertEquals("confiture", normaliseLabel("de la confiture", FR))
        assertEquals("oeuf", normaliseLabel("un œuf", FR))
        assertEquals("huile d olive", normaliseLabel("de l'huile d'olive", FR))
    }

    @Test
    fun `le meme mot reste quand il n est pas en tete`() {
        assertEquals("pain de mie", normaliseLabel("pain de mie", FR))
        assertEquals("blanc de poulet", normaliseLabel("blanc de poulet", FR))
    }

    @Test
    fun `un libelle qui n est fait que d articles ne laisse rien a chercher`() {
        assertEquals("", normaliseLabel("de la", FR))
    }

    @Test
    fun `la normalisation ne touche pas aux pluriels`() {
        // « haricots verts » se trouve tel quel.
        assertEquals("haricots verts", normaliseLabel("des haricots verts", FR))
    }

    @Test
    fun `le pluriel naif retire le s et le x`() {
        assertEquals("pomme", depluralise("pommes", FR))
        assertEquals("chou", depluralise("choux", FR))
    }

    @Test
    fun `la terminaison en aux redevient al, et passe avant la regle du x`() {
        assertEquals("cheval", depluralise("chevaux", FR))
    }

    @Test
    fun `chaque mot est traite, pas seulement le dernier`() {
        assertEquals("haricot vert", depluralise("haricots verts", FR))
    }

    @Test
    fun `un mot court reste entier`() {
        // « jus » n'est pas un pluriel.
        assertEquals("jus", depluralise("jus", FR))
    }

    // --- Anglais -------------------------------------------------------------------

    @Test
    fun `les articles anglais partent, et les mots de quantite avec eux`() {
        assertEquals("bread", normaliseLabel("the bread", EN))
        assertEquals("apple", normaliseLabel("an apple", EN))
        // Plusieurs articles en tete partent ensemble.
        assertEquals("glass of milk", normaliseLabel("a glass of milk", EN))
        assertEquals("bread", normaliseLabel("some bread", EN))
    }

    @Test
    fun `un article francais n est pas un article anglais, et reciproquement`() {
        // Les tables ne se melangent pas : un article d'une langue reste dans l'autre.
        assertEquals("the bread", normaliseLabel("the bread", FR))
        assertEquals("du pain", normaliseLabel("du pain", EN))
    }

    @Test
    fun `le meme mot anglais reste quand il n est pas en tete`() {
        assertEquals("cream of mushroom soup", normaliseLabel("cream of mushroom soup", EN))
    }

    @Test
    fun `le pluriel anglais retire le s`() {
        assertEquals("apple", depluralise("apples", EN))
        assertEquals("carrot", depluralise("carrots", EN))
    }

    @Test
    fun `les finales en ies redeviennent y, et passent avant la regle du es`() {
        assertEquals("berry", depluralise("berries", EN))
    }

    @Test
    fun `les sifflantes perdent leur es, et non leur s seul`() {
        assertEquals("dish", depluralise("dishes", EN))
        assertEquals("box", depluralise("boxes", EN))
        assertEquals("tomato", depluralise("tomatoes", EN))
    }

    @Test
    fun `un mot en double s n est pas un pluriel`() {
        // « glass », « cress », « bass » ne sont pas des pluriels.
        assertEquals("glass", depluralise("glass", EN))
        assertEquals("cress", depluralise("cress", EN))
        assertEquals("bass", depluralise("bass", EN))
    }

    @Test
    fun `chaque mot anglais est traite, pas seulement le dernier`() {
        assertEquals("green bean", depluralise("greens beans", EN))
    }

    private companion object {
        val FR = ContentLanguage.FRENCH
        val EN = ContentLanguage.ENGLISH
    }
}
