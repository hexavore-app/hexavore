package app.hexavore.domain.profile

import kotlin.math.roundToInt

/**
 * Le corps se saisit dans le système choisi mais **se range toujours en métrique** : un
 * profil restauré ailleurs décrit la même personne. Les quantités d'aliments, elles,
 * gardent leur unité de saisie.
 */

/** L'once avoirdupois fait exactement 0,45359237 kg pour seize d'entre elles. */
private const val KILOGRAMS_PER_POUND = 0.45359237

private const val CENTIMETRES_PER_INCH = 2.54

private const val INCHES_PER_FOOT = 12

fun kilogramsToPounds(kilograms: Double): Double = kilograms / KILOGRAMS_PER_POUND

fun poundsToKilograms(pounds: Double): Double = pounds * KILOGRAMS_PER_POUND

fun centimetresToInches(centimetres: Double): Double = centimetres / CENTIMETRES_PER_INCH

fun inchesToCentimetres(inches: Double): Double = inches * CENTIMETRES_PER_INCH

/** Une taille en pieds et pouces : personne ne la dit en pouces. */
data class FeetAndInches(val feet: Int, val inches: Int)

/**
 * Les pouces s'arrondissent avant d'être répartis : 182,88 cm donne six pieds, pas « 5
 * pieds 12 ».
 */
fun centimetresToFeetAndInches(centimetres: Double): FeetAndInches {
    val total = centimetresToInches(centimetres).roundToInt()
    return FeetAndInches(feet = total / INCHES_PER_FOOT, inches = total % INCHES_PER_FOOT)
}

/** Le chemin inverse. Des pouces au-delà de douze sont acceptés : ils s'additionnent. */
fun feetAndInchesToCentimetres(feet: Int, inches: Int): Double =
    inchesToCentimetres((feet * INCHES_PER_FOOT + inches).toDouble())
