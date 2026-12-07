package app.hexavore.domain.ai

import app.hexavore.domain.notice.KeyRejection

/**
 * Le reconnaisseur, qui retient si le fournisseur a refusé la clé. Un décorateur, pour que
 * tout chemin d'analyse passe par la règle.
 *
 * La sonde « Tester » n'y passe pas : elle affiche déjà son échec. Un succès efface le
 * souvenir ; une autre panne (réseau, quota) ne le touche pas.
 */
class NotingRecognizer(private val delegate: FoodRecognizer, private val rejection: KeyRejection) : FoodRecognizer {
    override suspend fun recognize(input: RecognitionInput): RecognitionOutcome {
        val outcome = delegate.recognize(input)
        when {
            outcome is RecognitionOutcome.Recognized -> rejection.clear()
            outcome is RecognitionOutcome.Failed && outcome.error == AiError.InvalidKey -> rejection.note()
            else -> Unit
        }
        return outcome
    }
}
