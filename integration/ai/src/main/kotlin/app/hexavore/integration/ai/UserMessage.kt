package app.hexavore.integration.ai

import app.hexavore.domain.ai.Correction
import app.hexavore.domain.ai.ProposedLine
import app.hexavore.domain.ai.RecognitionInput

/**
 * Le texte du message de l'utilisateur, le même pour tous les fournisseurs : la consigne
 * ou la phrase, puis la précision, puis la proposition à corriger. L'image, elle, se joint
 * à part, selon le format de chacun.
 */
internal fun RecognitionInput.userText(): String = when (this) {
    is RecognitionInput.Photo -> listOfNotNull(PHOTO_REQUEST, note, correction?.text())
    is RecognitionInput.Text -> listOfNotNull(description.ifBlank { null }, correction?.text())
}.joinToString(separator = "\n\n")

/**
 * La reprise, dans le message et non dans le prompt système : le format de réponse ne
 * change pas, seul le repas est mieux décrit. La liste rendue doit être complète, puisque
 * l'écran remplace toutes les lignes proposées.
 */
internal fun Correction.text(): String = buildString {
    append(PREVIOUS_PROPOSAL)
    lines.forEach { append("\n- ").append(it.describe()) }
    append("\n\n").append(USER_CORRECTION).append(' ').append(request)
    append("\n\n").append(CORRECTION_REQUEST)
}

private fun ProposedLine.describe(): String {
    val amount = quantity?.let { value ->
        val whole = value.toLong()
        if (value == whole.toDouble()) whole.toString() else value.toString()
    }
    return listOfNotNull(name, amount?.let { "$it $unit" }).joinToString(separator = ", ")
}

private const val PHOTO_REQUEST = "Analyse ce repas."
private const val PREVIOUS_PROPOSAL = "Ta proposition précédente :"
private const val USER_CORRECTION = "Ce que l'utilisateur corrige :"
private const val CORRECTION_REQUEST =
    "Corrige ta proposition en suivant sa précision, et rends la liste complète du repas."
