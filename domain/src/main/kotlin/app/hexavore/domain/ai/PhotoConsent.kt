package app.hexavore.domain.ai

/**
 * L'accord, donné **une fois**, pour que les photos partent chez le fournisseur d'IA.
 * Demandé avant la première photo ; redemandé si les données de l'application sont
 * effacées. Le mode texte n'en demande pas : une phrase tapée dit où elle va.
 */
interface PhotoConsent {
    suspend fun accepted(): Boolean

    suspend fun accept()
}
