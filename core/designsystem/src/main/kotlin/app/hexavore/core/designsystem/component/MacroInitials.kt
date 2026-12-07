package app.hexavore.core.designsystem.component

import androidx.annotation.StringRes
import app.hexavore.core.designsystem.R
import app.hexavore.domain.nutrition.Macro

/**
 * L'initiale d'une macro, dans la langue de l'application, la même pour l'hexagone et les
 * plats.
 */
val Macro.initialRes: Int
    @StringRes get() = when (this) {
        Macro.CALORIES -> R.string.ds_macro_initial_calories
        Macro.PROTEIN -> R.string.ds_macro_initial_protein
        Macro.CARBS -> R.string.ds_macro_initial_carbs
        Macro.SUGARS -> R.string.ds_macro_initial_sugars
        Macro.FAT -> R.string.ds_macro_initial_fat
        Macro.FIBER -> R.string.ds_macro_initial_fiber
    }
