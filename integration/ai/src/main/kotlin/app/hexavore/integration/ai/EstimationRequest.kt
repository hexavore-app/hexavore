package app.hexavore.integration.ai

/**
 * Les libellés, un par ligne, rien autour : une phrase invite à reformuler, et une
 * reformulation ne se rattache plus à sa ligne.
 */
internal fun List<String>.asRequest(): String = joinToString(separator = "\n")
