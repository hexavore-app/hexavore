package app.hexavore.domain.ai

/**
 * Un appel réel et minimal (le bouton « Tester »), sur la configuration du formulaire et
 * non celle enregistrée : une clé mal recopiée se découvre au moment de la coller, pas
 * devant l'assiette.
 */
fun interface AiProbe {
    suspend fun probe(configuration: AiConfiguration): ProbeOutcome
}

/** Ce qu'un essai apprend. */
sealed interface ProbeOutcome {
    /**
     * Le fournisseur a répondu avec cette clé et ce modèle.
     *
     * @param vision si le mode photo est utilisable, d'après [AiProvider.vision].
     */
    data class Reachable(val vision: Boolean) : ProbeOutcome

    data class Failed(val error: AiError) : ProbeOutcome
}
