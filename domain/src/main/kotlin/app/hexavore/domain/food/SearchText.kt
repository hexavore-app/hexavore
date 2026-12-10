package app.hexavore.domain.food

import java.text.Normalizer
import java.util.Locale

/**
 * La forme d'un nom dans l'index de recherche, et d'une saisie comparée : « creme brulee »
 * trouve « crème brûlée ».
 *
 * Fait ici et non par SQLite : FTS5 et `remove_diacritics 2` n'existent pas sous `minSdk
 * 26`. La même fonction s'applique aux deux bouts (import et saisie), d'où sa place dans
 * `:domain`.
 */
object SearchText {
    /**
     * Les ligatures que `NFD` ne défait pas : sans elles, « oeuf » ne trouverait pas
     * « œuf ».
     */
    private val LIGATURES = mapOf('œ' to "oe", 'æ' to "ae", 'ß' to "ss")

    /** Marques diacritiques, une fois la décomposition faite. */
    private val COMBINING_MARKS = "\\p{InCombiningDiacriticalMarks}+".toRegex()

    /** Tout ce qui n'est ni lettre ni chiffre coupe les mots, ce qui garde l'index lisible. */
    private val NON_WORD = "[^a-z0-9]+".toRegex()

    fun normalise(raw: String): String {
        val expanded = buildString(raw.length) {
            raw.forEach { character -> append(LIGATURES[character.lowercaseChar()] ?: character) }
        }
        return Normalizer
            .normalize(expanded, Normalizer.Form.NFD)
            .replace(COMBINING_MARKS, "")
            // `Locale.ROOT` : en turc, `I` minuscule donne `ı`.
            .lowercase(Locale.ROOT)
            .replace(NON_WORD, " ")
            .trim()
    }
}
