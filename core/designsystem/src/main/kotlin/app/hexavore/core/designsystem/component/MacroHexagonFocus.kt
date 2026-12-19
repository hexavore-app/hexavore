package app.hexavore.core.designsystem.component

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import app.hexavore.domain.nutrition.Macro

// Ce que la sélection fait à la figure, et comment la déclencher au doigt ou à la voix.

/**
 * Un quartier qui grossit et cinq qui s'éteignent : le grossissement seul ne se voit pas
 * sur un quartier presque vide, l'extinction seule ne dit pas lequel. Tout revient à un
 * sans sélection.
 */
@Composable
internal fun rememberEmphasis(selected: Macro?, spec: AnimationSpec<Float>): EmphasisStates = EmphasisStates(
    dim = Macro.entries.associateWith { macro ->
        val cible = if (selected == null || selected == macro) 1f else FADED_ALPHA
        animateFloatAsState(cible, spec, label = "extinction ${macro.name}")
    },
    zoom = Macro.entries.associateWith { macro ->
        animateFloatAsState(if (selected == macro) SELECTED_ZOOM else 1f, spec, label = "zoom ${macro.name}")
    },
)

/**
 * Les animations de l'attention, non lues. Les lire en composition recomposerait l'hexagone à
 * chaque image : on ne les lit qu'à la phase de dessin, avec [snapshot].
 */
internal class EmphasisStates(val dim: Map<Macro, State<Float>>, val zoom: Map<Macro, State<Float>>) {
    fun snapshot(): Emphasis = Emphasis(
        dim = dim.mapValues { it.value.value },
        zoom = zoom.mapValues { it.value.value },
    )
}

/** L'état d'attention de chaque quartier : ce qu'il garde de couleur, ce qu'il prend de place. */
internal data class Emphasis(val dim: Map<Macro, Float>, val zoom: Map<Macro, Float>)

/** Le quartier désigné ([macroAt]), ou `null` hors de la figure, ce qui referme. */
internal fun Modifier.quarterTaps(labelExtent: Float, onSelect: (Macro?) -> Unit): Modifier = composed {
    // Relu a chaque appui : le geste survit aux recompositions, pas la lambda.
    val choisir by rememberUpdatedState(onSelect)

    pointerInput(labelExtent) {
        detectTapGestures { tap ->
            val place = hexagonZone(size.width.toFloat(), size.height.toFloat(), labelExtent)
            choisir(
                macroAt(
                    tap = tap,
                    centre = Offset(size.width / 2f, size.height / 2f),
                    // Les lettres font partie de la cible.
                    reach = place.labelRadius + labelExtent,
                ),
            )
        }
    }
}

/**
 * Les six quartiers en actions d'accessibilité : six zones tactiles invisibles se
 * disputeraient le doigt et ne suivraient pas les triangles. Les valeurs sont dites par les
 * barres.
 */
internal fun Modifier.quarterActions(label: (Macro) -> String, onSelect: (Macro?) -> Unit): Modifier = semantics {
    customActions = Macro.entries.map { macro ->
        CustomAccessibilityAction(label(macro)) {
            onSelect(macro)
            true
        }
    }
}

/** Ce qu'un quartier éteint garde de sa couleur. Assez pour rester lisible, trop peu pour attirer l'œil. */
private const val FADED_ALPHA = 0.28f

/** Ce que le quartier touché prend de plus. Un rien : il avance, il ne saute pas. */
private const val SELECTED_ZOOM = 1.08f
