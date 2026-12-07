package app.hexavore.integration.ai

import app.hexavore.domain.ai.AiConfiguration
import app.hexavore.domain.ai.AiError
import app.hexavore.domain.ai.CatalogueTool
import app.hexavore.domain.ai.EstimationOutcome
import app.hexavore.domain.ai.RecognitionInput
import app.hexavore.domain.ai.RecognitionOutcome

/**
 * Ce qu'un fournisseur sait faire. La configuration est un paramètre : elle change, l'objet
 * dure, et `FoodRecognizer` ne parle pas de clés. Reconnaître et estimer partagent ici le
 * même fournisseur et la même pile.
 */
internal interface ProviderRecognizer {
    suspend fun recognize(input: RecognitionInput, configuration: AiConfiguration): RecognitionOutcome

    /**
     * L'estimation pour 100 g de libellés qu'aucune base ne connaît : un autre prompt, la
     * même route.
     */
    suspend fun estimate(labels: List<String>, configuration: AiConfiguration): EstimationOutcome

    /**
     * La reconnaissance avec outils, sur plusieurs tours. Par défaut un échec : l'appelant
     * retombe sur l'analyse ordinaire.
     */
    suspend fun deepRecognize(
        input: RecognitionInput,
        configuration: AiConfiguration,
        catalogue: CatalogueTool,
    ): RecognitionOutcome = RecognitionOutcome.Failed(AiError.NothingRecognized)
}
