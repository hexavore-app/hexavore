package app.hexavore.feature.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Ce qu'un défilement cède au repli du calendrier : un doigt qui monte replie d'abord
 * (delta consommé, sinon la page bondit). Rien si déjà replié, si le doigt descend ou si le
 * geste est horizontal. La connexion n'est posée que sur le contenu sous le calendrier,
 * pour que défiler dans le mois ne le referme pas.
 */
internal fun collapsingDelta(expanded: Boolean, available: Offset): Offset =
    if (expanded && available.y < 0f) available else Offset.Zero

/**
 * Ce qu'une traction vers le bas accumule quand la page est en haut, pour déplier le
 * calendrier. [atTop] est demandé : l'étirement d'Android consomme le reste du défilement.
 * Remis à zéro si déjà déplié, pas en haut, pas un doigt (un lancer qui bute) ou si le
 * doigt ne descend pas.
 */
internal fun pulledBy(previous: Float, expanded: Boolean, atTop: Boolean, available: Offset, byUser: Boolean): Float {
    // Le geste, puis ce que l'ecran permet.
    val tire = byUser && available.y > 0f
    val ouvrable = !expanded && atTop

    return if (tire && ouvrable) previous + available.y else 0f
}

/** Environ un centimètre : en deçà, c'est un rebond. */
internal val ExpandPull: Dp = 48.dp
