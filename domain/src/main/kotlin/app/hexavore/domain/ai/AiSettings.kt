package app.hexavore.domain.ai

/**
 * La configuration active, `null` si rien n'est configuré : les boutons IA sont alors
 * visibles et grisés. Une lecture et non un flux : une analyse en cours ne change pas de
 * fournisseur.
 */
fun interface AiSettings {
    suspend fun current(): AiConfiguration?
}
