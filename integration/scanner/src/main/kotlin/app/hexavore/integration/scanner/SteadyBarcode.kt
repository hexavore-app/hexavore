package app.hexavore.integration.scanner

import app.hexavore.domain.food.Barcode

/**
 * L'anti-rebond : un code n'est retenu qu'après deux lectures identiques consécutives, puis
 * plus rien jusqu'à [resume]. Une lecture que [Barcode] refuse casse la suite. Pur, et sans
 * synchronisation : un seul fil s'en sert.
 */
class SteadyBarcode {
    private var previous: Barcode? = null
    private var settled = false

    /** Le code quand cette lecture confirme la précédente, `null` sinon. */
    fun read(raw: String): Barcode? {
        if (settled) return null

        val code = Barcode.of(raw)
        val agreed = code != null && code == previous
        previous = code
        settled = agreed

        return code.takeIf { agreed }
    }

    /**
     * Rouvre la lecture, en effaçant la mémoire : sinon la première image confirmerait le
     * code déjà traité.
     */
    fun resume() {
        previous = null
        settled = false
    }
}
