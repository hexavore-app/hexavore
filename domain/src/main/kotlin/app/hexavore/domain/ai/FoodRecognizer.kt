package app.hexavore.domain.ai

/**
 * Extrait les aliments d'une photo ou d'une description.
 *
 * Il ne produit **aucune valeur nutritionnelle** : le modèle identifie et estime les
 * quantités, le résolveur calcule les macros depuis des bases traçables (résultats
 * reproductibles et sourcés). Aucune exception ne franchit ce port : clé refusée, quota ou
 * réponse illisible sont des cas d'[AiError].
 */
fun interface FoodRecognizer {
    suspend fun recognize(input: RecognitionInput): RecognitionOutcome
}

/** Ce qu'on soumet au modèle. Deux formes aujourd'hui, le même pipeline derrière. */
sealed interface RecognitionInput {
    /** Ce que l'utilisateur a écrit : la phrase, ou la précision jointe à la photo. */
    val request: String?

    /** Une proposition à corriger, `null` pour une première analyse. */
    val correction: Correction?

    /**
     * Une photo du repas et la précision de l'utilisateur (« l'assiette fait 24 cm »), qui
     * aide le modèle sur les quantités. Pas une `data class` : l'égalité d'un `ByteArray`
     * serait fausse.
     */
    class Photo(val jpeg: ByteArray, val note: String?, override val correction: Correction? = null) :
        RecognitionInput {
        override val request: String? get() = note
    }

    /** Une phrase : « un bol de riz et deux œufs ». */
    data class Text(val description: String, override val correction: Correction? = null) : RecognitionInput {
        override val request: String get() = description
    }
}

/**
 * Une proposition à reprendre : ce que le modèle avait rendu, tel que l'écran le montre
 * (corrections à la main comprises), et ce que l'utilisateur dit qui ne va pas.
 */
data class Correction(val lines: List<ProposedLine>, val request: String)

/** Une ligne de la proposition précédente : un nom, une quantité, son unité. */
data class ProposedLine(val name: String, val quantity: Double?, val unit: String)

/**
 * Ce que la reconnaissance peut répondre. Pas un `Result`, qui exigerait une `Throwable` :
 * ces échecs sont attendus.
 */
sealed interface RecognitionOutcome {
    /** Au moins une ligne exploitable. Jamais zéro : voir [AiError.NothingRecognized]. */
    data class Recognized(val recognition: Recognition) : RecognitionOutcome

    data class Failed(val error: AiError) : RecognitionOutcome
}
