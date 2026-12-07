package app.hexavore.domain.resolution

/**
 * Ce que pèse une quantité estimée, et si l'application a dû deviner ([guessed]) : « 1
 * bol » ne doit pas s'afficher avec l'autorité de « 250 g ».
 */
data class ConvertedQuantity(val grams: Double, val guessed: Boolean)
