package app.hexavore.domain.language

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * La détection automatique et le repli, avec les langues du système en paramètre. Que la
 * langue s'applique vraiment ne se voit qu'en ouvrant l'application.
 */
class LanguageTest {
    @Test
    fun `une langue imposee ne regarde pas le telephone`() {
        val impose = LanguageMode.Chosen(ContentLanguage.FRENCH)

        // Impose, meme sur un telephone anglophone.
        assertEquals(ContentLanguage.FRENCH, impose.resolve(listOf("en-US", "en-GB")))
    }

    @Test
    fun `suivre le systeme retient la premiere langue que l application sait ecrire`() {
        val suivre = LanguageMode.System

        assertEquals(ContentLanguage.FRENCH, suivre.resolve(listOf("fr-FR")))
        assertEquals(ContentLanguage.ENGLISH, suivre.resolve(listOf("en-GB")))
    }

    @Test
    fun `la liste entiere est parcourue, dans son ordre`() {
        // La seconde langue preferee compte.
        assertEquals(ContentLanguage.FRENCH, LanguageMode.System.resolve(listOf("de-DE", "fr-FR")))
        assertEquals(ContentLanguage.ENGLISH, LanguageMode.System.resolve(listOf("de-DE", "en-US", "fr-FR")))
    }

    @Test
    fun `une langue inconnue retombe sur l anglais, jamais sur le francais`() {
        // Le repli est l'anglais de `values/`.
        assertEquals(ContentLanguage.ENGLISH, LanguageMode.System.resolve(listOf("ja-JP")))
        assertEquals(ContentLanguage.ENGLISH, LanguageMode.System.resolve(emptyList()))
    }

    @Test
    fun `la region ne compte pas, et les deux ecritures de l etiquette non plus`() {
        // Comme Android : `fr-CA`, `fr_FR` et `FR` sont du francais.
        assertEquals(ContentLanguage.FRENCH, ContentLanguage.ofTag("fr-CA"))
        assertEquals(ContentLanguage.FRENCH, ContentLanguage.ofTag("fr_FR"))
        assertEquals(ContentLanguage.FRENCH, ContentLanguage.ofTag("FR"))
        assertEquals(null, ContentLanguage.ofTag("frisian"))
        assertEquals(null, ContentLanguage.ofTag(null))
    }

    @Test
    fun `le code d un reglage survit a un renommage de classe`() {
        // Le code stocke, pas un nom de type Kotlin.
        assertEquals("system", LanguageMode.System.code)
        assertEquals("fr", LanguageMode.Chosen(ContentLanguage.FRENCH).code)
        assertEquals(LanguageMode.Chosen(ContentLanguage.ENGLISH), LanguageMode.ofCode("en"))
        assertEquals(LanguageMode.System, LanguageMode.ofCode("system"))
    }

    @Test
    fun `un code illisible se lit comme aucun choix`() {
        // Une valeur illisible ne fait pas tomber le demarrage.
        assertEquals(LanguageMode.System, LanguageMode.ofCode("klingon"))
        assertEquals(LanguageMode.System, LanguageMode.ofCode(null))
    }

    @Test
    fun `la liste des choix se deduit des langues, elle ne s ecrit pas`() {
        // Une langue ajoutee apparait seule dans les reglages.
        assertEquals(ContentLanguage.entries.size + 1, LanguageMode.ALL.size)
        assertEquals(LanguageMode.System, LanguageMode.ALL.first())
        assertEquals(
            ContentLanguage.entries.map { LanguageMode.Chosen(it) },
            LanguageMode.ALL.drop(1),
        )
    }
}
