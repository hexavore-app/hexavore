package app.hexavore.integration.ai

/**
 * L'effort, à la place de `temperature` : `low` pour une tâche de perception. Pas encore
 * calibré.
 */
private const val EFFORT = "low"

/**
 * L'effort, ou `null` pour un modèle qui le refuse (Haiku 4.5, Sonnet 4.5, Opus d'avant
 * 4.6 : `400`). Une liste de refus : un modèle à venir l'acceptera.
 */
internal fun effortFor(model: String): String? = EFFORT.takeUnless { NO_EFFORT.any(model::startsWith) }

/** Les préfixes des modèles sans `effort`, identifiants datés compris (`claude-opus-4-20250514`). */
private val NO_EFFORT = listOf(
    "claude-3",
    "claude-haiku-4",
    "claude-sonnet-4-0",
    "claude-sonnet-4-2",
    "claude-sonnet-4-5",
    "claude-opus-4-0",
    "claude-opus-4-1",
    "claude-opus-4-2",
    "claude-opus-4-5",
)
