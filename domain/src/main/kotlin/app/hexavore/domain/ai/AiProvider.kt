package app.hexavore.domain.ai

/**
 * Un fournisseur de reconnaissance. L'énumération ne porte que les fournisseurs
 * implémentés : le `when` de la fabrique est exhaustif, donc une entrée sans classe ne
 * compile pas. [displayName] et [consoleUrl] ne se traduisent pas.
 */
enum class AiProvider(
    val displayName: String,
    /** Modifiable par l'utilisateur : c'est ce qui rend un relais ou un modèle local branchable. */
    val defaultBaseUrl: String,
    /**
     * Les modèles proposés, relevés sur la documentation et non écrits de mémoire : un
     * identifiant faux rend un `404`. Le champ reste libre.
     */
    val suggestedModels: List<String>,
    val vision: VisionSupport,
    /** Où obtenir une clé. Vide pour le relais générique. */
    val consoleUrl: String = "",
    /** Celui qu'on met en avant, un seul : le plus simple à mettre en route. */
    val recommended: Boolean = false,
    /**
     * Le fournisseur sait-il appeler des outils (analyse approfondie) ? Vrai seulement là
     * où la forme d'appel a été vérifiée.
     */
    val tooling: Boolean = false,
    /**
     * Proposé, ou tenu en réserve faute d'un appel réel vérifié. Le code existe et passe
     * ses tests ; le repasser à `READY` suffit.
     */
    val status: ProviderStatus = ProviderStatus.READY,
    /** A-t-il un palier gratuit suffisant ? C'est ce qui décide quelqu'un qui découvre. */
    val free: Boolean = false,
    /** L'adresse se choisit-elle ? Seulement pour [COMPATIBLE], dont c'est le réglage. */
    val editableBaseUrl: Boolean = false,
) {
    ANTHROPIC(
        displayName = "Anthropic",
        defaultBaseUrl = "https://api.anthropic.com/",
        // Haiku 5.5 et non 4.5 : la 4.5 refuse le parametre `effort` (400).
        suggestedModels = listOf("claude-opus-5", "claude-sonnet-5", "claude-haiku-5-5"),
        vision = VisionSupport.ALWAYS,
        consoleUrl = "https://platform.claude.com/settings/keys",
        tooling = true,
    ),

    GEMINI(
        displayName = "Google Gemini",
        free = true,
        defaultBaseUrl = "https://generativelanguage.googleapis.com/",
        suggestedModels = listOf("gemini-3.5-flash-lite", "gemini-3.7-flash", "gemini-2.5-flash"),
        vision = VisionSupport.ALWAYS,
        consoleUrl = "https://aistudio.google.com/api-keys",
        recommended = true,
        tooling = true,
    ),

    OPENAI(
        displayName = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/",
        suggestedModels = listOf("gpt-5.6-luna", "gpt-5.6-terra", "gpt-5.6-sol"),
        vision = VisionSupport.ALWAYS,
        status = ProviderStatus.SUSPENDED,
    ),

    DEEPSEEK(
        displayName = "DeepSeek",
        defaultBaseUrl = "https://api.deepseek.com/",
        suggestedModels = listOf("deepseek-v4-flash", "deepseek-v4-pro"),
        status = ProviderStatus.SUSPENDED,
        // Sa documentation ne promet pas la lecture d'images : c'est le sondage qui
        // tranche.
        vision = VisionSupport.MODEL_DEPENDENT,
    ),

    MISTRAL(
        displayName = "Mistral",
        defaultBaseUrl = "https://api.mistral.ai/",
        suggestedModels = listOf("mistral-small-2603", "mistral-medium-3505", "mistral-large-2512"),
        vision = VisionSupport.MODEL_DEPENDENT,
        status = ProviderStatus.SUSPENDED,
    ),

    /**
     * N'importe quel service qui parle comme OpenAI : OpenRouter, Groq, Ollama, LM
     * Studio... Pas d'adresse par defaut.
     */
    COMPATIBLE(
        displayName = "Compatible OpenAI",
        defaultBaseUrl = "",
        suggestedModels = emptyList(),
        vision = VisionSupport.MODEL_DEPENDENT,
        status = ProviderStatus.SUSPENDED,
        editableBaseUrl = true,
    ),
}

/** Proposé, ou tenu en réserve jusqu'à un appel réel sur un vrai compte. */
enum class ProviderStatus {
    READY,
    SUSPENDED,
}

/**
 * Si le fournisseur lit les images pour toute sa gamme, ou selon le modèle (le bouton
 * « Tester » tranche alors).
 */
enum class VisionSupport {
    /** Toute la gamme lit les images. */
    ALWAYS,

    /** Cela dépend du modèle : à éprouver avant tout usage réel. */
    MODEL_DEPENDENT,
}
