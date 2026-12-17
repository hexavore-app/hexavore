package app.hexavore.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * Ce que l'hexagone montre en plus de la journée : le quartier regardé de près, le halo
 * d'un plat neuf, et si son dessin de lancement a déjà eu lieu. Tenus par l'accueil, qui les
 * remet à chaque jour et à chaque nouvelle.
 */
@Stable
internal class DayFigure(val focus: MacroFocus, val halo: HaloState, val drawn: Boolean)

/**
 * Vrai une fois le dessin de lancement joué. Faux au premier contenu : l'hexagone et le chiffre
 * partent alors de zéro. Le drapeau suit la vie de l'écran : ni la rotation ni le retour sur
 * l'accueil ne le rejouent, un nouveau lancement oui.
 */
@Composable
internal fun rememberHexagonDrawn(state: HomeUiState): Boolean {
    var drawn by rememberSaveable { mutableStateOf(false) }
    val hasContent = state is HomeUiState.Content
    LaunchedEffect(hasContent) { if (hasContent) drawn = true }
    return drawn
}
