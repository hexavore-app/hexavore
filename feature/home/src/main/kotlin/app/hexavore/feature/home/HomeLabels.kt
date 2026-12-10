package app.hexavore.feature.home

import androidx.annotation.StringRes
import app.hexavore.domain.nutrition.Macro
import java.text.NumberFormat

internal val Macro.labelRes: Int
    @StringRes get() = when (this) {
        Macro.CALORIES -> R.string.macro_calories
        Macro.PROTEIN -> R.string.macro_protein
        Macro.CARBS -> R.string.macro_carbs
        Macro.SUGARS -> R.string.macro_sugars
        Macro.FAT -> R.string.macro_fat
        Macro.FIBER -> R.string.macro_fiber
    }

/**
 * Une quantité en grammes, au séparateur de la langue, une décimale au plus, aucune si
 * entière.
 */
internal fun formatGrams(value: Double): String =
    NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }.format(value)
