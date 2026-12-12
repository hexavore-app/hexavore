package app.hexavore.feature.home

import androidx.compose.runtime.Stable

/**
 * Ce que l'hexagone montre en plus de la journée : le quartier regardé de près, et le halo
 * d'un plat neuf. Tenus par l'accueil, qui les remet à chaque jour et à chaque nouvelle.
 */
@Stable
internal class DayFigure(val focus: MacroFocus, val halo: HaloState)
