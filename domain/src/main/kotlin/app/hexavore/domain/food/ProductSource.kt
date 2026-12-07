package app.hexavore.domain.food

/**
 * La source **distante** de fiches produit, par code-barres. Lue après [BarcodeLookup], le
 * catalogue local. Aucune exception ne franchit ce port : une panne réseau est un cas de
 * [ProductLookup].
 */
fun interface ProductSource {
    suspend fun byBarcode(code: Barcode): ProductLookup
}

/**
 * Ce que la source distante peut répondre. « Inconnu » et « injoignable » invitent tous
 * deux à créer la fiche, mais le second ne prétend pas que le produit n'existe pas.
 */
sealed interface ProductLookup {
    /**
     * La fiche, avec un identifiant provisoire si elle vient de ce port, définitif si elle
     * vient de `LookupBarcode`.
     */
    data class Found(val food: Food) : ProductLookup

    /** Open Food Facts ne connaît pas ce code. Une fiche sans nom compte comme inconnue. */
    data object Unknown : ProductLookup

    /** La question n'a pas pu être posée : hors ligne, ou le service refuse. */
    data object Unreachable : ProductLookup
}
