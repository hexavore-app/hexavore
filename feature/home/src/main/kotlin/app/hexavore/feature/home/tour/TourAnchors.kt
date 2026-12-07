package app.hexavore.feature.home.tour

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import app.hexavore.domain.nutrition.Macro

/**
 * Ce que le tour désigne et où c'est : chaque élément se mesure par [tourAnchor] et dépose
 * son rectangle ici. Sans ancre, l'étape parle au centre. Un état partagé, pour ne pas
 * descendre un paramètre dans dix signatures.
 */
@Stable
class TourAnchors {
    private val rects = mutableStateMapOf<TourTarget, Rect>()

    operator fun get(target: TourTarget): Rect? = rects[target]

    internal fun place(target: TourTarget, rect: Rect) {
        rects[target] = rect
    }

    /**
     * Le quartier que le tour met en avant, ou `null`. L'hexagone l'éclaire par son propre
     * mécanisme (celui du doigt).
     */
    var spotlight: Macro? by mutableStateOf(null)
        internal set
}

/**
 * Déclare l'élément dont le tour parle. `boundsInRoot` : même origine que le voile, ramenée
 * par [seenFrom].
 */
fun Modifier.tourAnchor(anchors: TourAnchors, target: TourTarget): Modifier =
    onGloballyPositioned { anchors.place(target, it.boundsInRoot()) }

/**
 * Le rectangle d'une ancre vu depuis le voile, posé en [origin] de la racine (en paysage,
 * l'encoche les décale).
 */
internal fun Rect.seenFrom(origin: Offset): Rect = translate(-origin)

/** Une ancre, ou rien quand il n'y a pas de tour. */
fun Modifier.tourAnchorOrNot(anchors: TourAnchors?, target: TourTarget): Modifier =
    if (anchors == null) this else tourAnchor(anchors, target)

/** Les endroits que le tour désigne, un par élément. */
enum class TourTarget {
    /** Le bloc de la journée : l'hexagone et ce qu'il porte. */
    DAY,

    /** La figure, pour les six étapes de macros ([TourAnchors.spotlight] dit le quartier). */
    HEXAGON,

    /** Le bandeau des sept jours. */
    CALENDAR,

    /** Le champ de description, celui qui parle à l'IA. */
    FIELD,

    /** L'appareil photo. */
    CAMERA,

    /** Le « + », et les trois façons d'ajouter qu'il cache. */
    MORE,

    /** L'accès aux réglages, en haut à droite. */
    SETTINGS,
}
