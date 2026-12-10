package app.hexavore.integration.ai

import app.hexavore.domain.ai.AiConfiguration
import app.hexavore.domain.ai.AiError
import app.hexavore.domain.ai.AiProbe
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.AiSettings
import app.hexavore.domain.ai.AiUsageLog
import app.hexavore.domain.ai.BUSY_RETRY_DELAY_MILLIS
import app.hexavore.domain.ai.CatalogueTool
import app.hexavore.domain.ai.EstimationOutcome
import app.hexavore.domain.ai.FoodRecognizer
import app.hexavore.domain.ai.NutritionEstimator
import app.hexavore.domain.ai.ProbeOutcome
import app.hexavore.domain.ai.RecognitionInput
import app.hexavore.domain.ai.RecognitionOutcome
import app.hexavore.domain.ai.TokenUsage
import app.hexavore.domain.ai.VisionSupport
import app.hexavore.domain.language.ContentLanguage
import app.hexavore.domain.language.ContentLanguages
import kotlinx.coroutines.delay

/**
 * La fabrique, le seul endroit qui sache qu'il existe plusieurs fournisseurs. Un `when`
 * exhaustif plutôt qu'une carte Hilt : un fournisseur sans classe ne compile pas. La
 * configuration est relue à chaque appel.
 */
internal class ConfiguredRecognizer(
    private val settings: AiSettings,
    private val languages: ContentLanguages,
    private val usage: AiUsageLog,
    private val catalogue: CatalogueTool,
    private val providers: ProviderRecognizers,
) : FoodRecognizer,
    NutritionEstimator,
    AiProbe {
    override suspend fun recognize(input: RecognitionInput): RecognitionOutcome {
        val configuration = settings.current() ?: return RecognitionOutcome.Failed(AiError.NoProviderConfigured)
        val provider = configuration.provider.recognizer()
        val outcome = provider.analyse(input, configuration)

        usage.recordIfBilled(configuration, outcome.billing())
        return outcome
    }

    /**
     * L'analyse approfondie, avec repli sur l'ordinaire quand la boucle échoue (le second
     * appel se paie, sur l'échec seulement). Pas de repli sur une erreur qui se
     * reproduirait ([worthRetrying]).
     */
    private suspend fun ProviderRecognizer.analyse(
        input: RecognitionInput,
        configuration: AiConfiguration,
    ): RecognitionOutcome {
        if (!configuration.deepAnalysis) return recognize(input, configuration)

        val deep = deepRecognize(input, configuration, catalogue)
        return when {
            deep is RecognitionOutcome.Recognized -> deep
            deep is RecognitionOutcome.Failed && deep.error.worthRetrying -> recognize(input, configuration)
            else -> deep
        }
    }

    /**
     * L'estimation. Sans configuration ou sans libellé, aucun appel : les lignes restent à
     * compléter à la main.
     */
    override suspend fun estimate(labels: List<String>): EstimationOutcome = when {
        labels.isEmpty() -> EstimationOutcome.Estimated(emptyList())
        else ->
            settings
                .current()
                ?.let { configuration ->
                    val outcome = configuration.provider.recognizer().estimate(labels, configuration)
                    usage.recordIfBilled(configuration, outcome.billing())
                    outcome
                }
                ?: EstimationOutcome.Failed(AiError.NoProviderConfigured)
    }

    /**
     * Le sondage est une vraie reconnaissance, sur une phrase minuscule : le même chemin
     * que la première photo. Avec la configuration du formulaire, pas celle enregistrée.
     */
    override suspend fun probe(configuration: AiConfiguration): ProbeOutcome {
        val probe = RecognitionInput.Text(languages.current().probe)
        val recognizer = configuration.provider.recognizer()

        // Un fournisseur deborde ne dit rien de la cle : on relance en silence.
        var outcome = recognizer.recognize(probe, configuration)
        if (outcome.busy()) {
            delay(BUSY_RETRY_DELAY_MILLIS)
            outcome = recognizer.recognize(probe, configuration)
        }

        return when (outcome) {
            is RecognitionOutcome.Recognized -> configuration.provider.reachable()
            is RecognitionOutcome.Failed -> outcome.error.toProbe(configuration.provider)
        }
    }

    /**
     * Six fournisseurs, quatre implémentations : les quatre derniers parlent
     * `chat/completions`.
     */
    private fun AiProvider.recognizer(): ProviderRecognizer = when (this) {
        AiProvider.ANTHROPIC -> providers.anthropic
        AiProvider.GEMINI -> providers.gemini
        AiProvider.OPENAI -> providers.openAi
        AiProvider.DEEPSEEK, AiProvider.MISTRAL, AiProvider.COMPATIBLE -> providers.compatible
    }
}

/**
 * Ce qu'une issue dit de la configuration : une réponse illisible ou vide prouve que la clé
 * et le modèle marchent.
 */
private fun RecognitionOutcome.busy(): Boolean = this is RecognitionOutcome.Failed && error == AiError.ProviderBusy

private fun AiError.toProbe(provider: AiProvider): ProbeOutcome = when (this) {
    AiError.Unparseable, AiError.NothingRecognized -> provider.reachable()
    else -> ProbeOutcome.Failed(this)
}

/**
 * Les quatre implémentations, en un objet (seuil de paramètres). [ConfiguredRecognizer]
 * seul sait qui va à qui.
 */
internal data class ProviderRecognizers(
    val anthropic: ProviderRecognizer,
    val gemini: ProviderRecognizer,
    val openAi: ProviderRecognizer,
    val compatible: ProviderRecognizer,
)

/** La vision, connue pour les fournisseurs dont toute la gamme lit les images. */
private fun AiProvider.reachable() = ProbeOutcome.Reachable(vision = vision == VisionSupport.ALWAYS)

/** Aussi court que possible (le sondage se paie), dans la langue du prompt. */
private val ContentLanguage.probe: String
    get() = when (this) {
        ContentLanguage.FRENCH -> "un verre d'eau"
        ContentLanguage.ENGLISH -> "a glass of water"
    }

/**
 * Ce qu'un appel a coûté. On compte ce qui est facturé : une réponse illisible ou vide
 * l'est, sans jetons connus ; une clé refusée ou un réseau absent non.
 */
private sealed interface Billing {
    /** Le fournisseur a répondu, et voici ce qu'il a compté — s'il l'a dit. */
    data class Billed(val usage: TokenUsage?) : Billing

    /** Rien n'a été produit, donc rien n'a été facturé. */
    data object None : Billing
}

private fun RecognitionOutcome.billing(): Billing = when (this) {
    is RecognitionOutcome.Recognized -> Billing.Billed(recognition.usage)
    is RecognitionOutcome.Failed -> error.billing()
}

private fun EstimationOutcome.billing(): Billing = when (this) {
    is EstimationOutcome.Estimated -> Billing.Billed(usage)
    is EstimationOutcome.Failed -> error.billing()
}

/** Seules une réponse illisible et une réponse sans rien d'exploitable sont facturées. */
private fun AiError.billing(): Billing = when (this) {
    AiError.Unparseable, AiError.NothingRecognized -> Billing.Billed(usage = null)
    else -> Billing.None
}

private suspend fun AiUsageLog.recordIfBilled(configuration: AiConfiguration, billing: Billing) {
    if (billing is Billing.Billed) record(configuration.provider, configuration.model, billing.usage)
}

/**
 * Un second essai sans outils, sauf pour ce qui se reproduira (réseau, clé, quota) : seuls
 * les échecs de la boucle se rattrapent.
 */
private val AiError.worthRetrying: Boolean
    get() = this !is AiError.NoNetwork &&
        this !is AiError.InvalidKey &&
        this !is AiError.QuotaExceeded &&
        // Un fournisseur debordé l'est pour les deux chemins ; c'est `AnalyseMeal` qui
        // attend.
        this !is AiError.ProviderBusy
