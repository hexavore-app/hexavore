package app.hexavore.domain.backup

/**
 * Les réglages et les secrets, hors du journal. Celui qui les range les efface tous : une
 * liste tenue par le cas d'usage en oubliait.
 */
fun interface StoredPreferences {
    /**
     * Vide les réglages et oublie les clés. **Irréversible.** La clé du trousseau matériel
     * reste : sans chiffré, elle ne dit rien.
     */
    suspend fun erase()
}
