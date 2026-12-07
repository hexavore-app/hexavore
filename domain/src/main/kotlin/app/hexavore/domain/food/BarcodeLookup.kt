package app.hexavore.domain.food

/**
 * Le catalogue **local** par code-barres : instantané, et disponible en mode avion.
 * `LookupBarcode` le lit avant [ProductSource].
 *
 * Ne rend jamais une fiche de l'ANSES (son `source_ref` est un code CIQUAL, pas un
 * code-barres). Un aliment personnel passe devant un produit en cache du même code.
 */
fun interface BarcodeLookup {
    suspend fun byBarcode(code: Barcode): Food?
}
