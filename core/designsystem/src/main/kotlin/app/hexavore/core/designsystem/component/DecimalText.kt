package app.hexavore.core.designsystem.component

import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/**
 * Un nombre écrit dans la langue de l'application : « 65,3 », « 65.3 », « 64 ». Sans
 * séparateur de milliers, car le texte préremplit des champs numériques. La langue est
 * celle qu'impose `AppCompatDelegate`.
 */
fun Double.asDecimalText(fractionDigits: Int = 1, locale: Locale = Locale.getDefault()): String =
    NumberFormat.getNumberInstance(locale).apply {
        maximumFractionDigits = fractionDigits
        isGroupingUsed = false
        roundingMode = RoundingMode.HALF_UP
    }.format(this)

/** Le nombre d'un champ, virgule ou point. Vide ou illisible : `null`. */
fun String.toDecimalOrNull(): Double? = trim().replace(',', '.').toDoubleOrNull()
