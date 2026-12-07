package app.hexavore.domain.ai

/**
 * Ce qui peut empêcher une analyse d'aboutir. Le code HTTP ne remonte jamais à l'écran :
 * chaque cas a son message, et la plupart une action (réglages, réessayer, saisie
 * manuelle).
 */
sealed interface AiError {
    /** Aucune clé enregistrée : les modes IA sont visibles mais grisés. */
    data object NoProviderConfigured : AiError

    /** `401`, `403`. La clé est là mais le fournisseur la refuse. */
    data object InvalidKey : AiError

    /** `429`, ou crédits épuisés. La clé est bonne, l'appel ne passera pas maintenant. */
    data object QuotaExceeded : AiError

    /**
     * `503`, `529` : le fournisseur est débordé. Ni un quota ([QuotaExceeded]) ni une panne
     * ([Server]) : il suffit de revenir dans un instant. Rien n'est facturé, donc
     * `AnalyseMeal` relance une fois seul.
     */
    data object ProviderBusy : AiError

    data object NoNetwork : AiError

    data object Timeout : AiError

    /** Le modèle ne lit pas les images. Détecté dès l'enregistrement de la clé. */
    data object VisionUnsupported : AiError

    /** La réponse n'est pas exploitable : ni tableau, ni objet qui en contienne un. */
    data object Unparseable : AiError

    /**
     * Réponse lisible mais sans aucune ligne. Distinct d'[Unparseable] : on reprend la
     * photo au lieu de réessayer, et l'écran de validation ne s'ouvre jamais vide.
     */
    data object NothingRecognized : AiError

    /**
     * Tout le reste, avec le statut et [detail], le message brut du fournisseur (`null`
     * s'il manque). Affiché seulement par le bouton « Tester » des réglages, où il nomme le
     * champ refusé ou le compte sans crédit.
     */
    data class Server(val status: Int, val detail: String? = null) : AiError
}

/**
 * Délai avant la relance sur [ProviderBusy]. Non calibré : plus court, on retombe dans
 * l'embouteillage ; plus long, l'application semble figée.
 */
const val BUSY_RETRY_DELAY_MILLIS: Long = 3_000

/**
 * Au-delà, l'analyse dit qu'elle tarde (une analyse répond en 2 à 6 s, une relance en
 * ajoute 3). La note n'interrompt rien.
 */
const val SLOW_ANALYSIS_MILLIS: Long = 10_000
