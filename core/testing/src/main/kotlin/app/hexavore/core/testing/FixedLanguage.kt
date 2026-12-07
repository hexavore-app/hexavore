package app.hexavore.core.testing

import app.hexavore.domain.language.ContentLanguage
import app.hexavore.domain.language.ContentLanguages
import app.hexavore.domain.language.SystemLanguages

/**
 * La langue de contenu, français par défaut (les décors le sont). Modifiable : un
 * changement de langue ne recrée pas les `ViewModel`.
 */
class FixedLanguage(var language: ContentLanguage = ContentLanguage.FRENCH) : ContentLanguages {
    override fun current(): ContentLanguage = language
}

/** Les langues du système : une liste, pour éprouver l'ordre de préférence. */
class FixedSystemLanguages(var tags: List<String> = listOf("fr-FR")) : SystemLanguages {
    override fun tags(): List<String> = tags
}
