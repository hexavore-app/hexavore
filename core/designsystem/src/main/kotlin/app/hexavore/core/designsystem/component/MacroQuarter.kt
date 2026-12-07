package app.hexavore.core.designsystem.component

import androidx.compose.runtime.Immutable

/**
 * Ce qu'un quartier de l'hexagone montre.
 *
 * @param ratio avancement, 1 à l'objectif. Au-delà, le quartier sort du contour.
 */
@Immutable
data class MacroQuarter(val ratio: Float)
