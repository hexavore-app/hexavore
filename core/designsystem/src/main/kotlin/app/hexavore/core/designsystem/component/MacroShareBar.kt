package app.hexavore.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.domain.nutrition.Macro
import kotlin.math.roundToInt

/**
 * La part qu'un plat a prise sur la journée, en un trait sans valeur ni échelle. Pleine
 * au-delà de l'objectif. Muette pour TalkBack : la ligne annonce déjà le chiffre.
 *
 * @param share part dans `[0, 1]`, plafonnée par l'appelant.
 */
@Composable
fun MacroShareBar(macro: Macro, share: Float, modifier: Modifier = Modifier) {
    val palette = NeonTheme.macros[macro]

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(BarHeight)
            .clearAndSetSemantics { }
            .clip(RoundedCornerShape(BarHeight / 2))
            // La piste est la teinte de la macro, assourdie : pas de septieme couleur.
            .background(palette.base.copy(alpha = TRACK_ALPHA)),
    ) {
        Box(
            modifier = Modifier
                .height(BarHeight)
                // `layout` et non `fillMaxWidth(fraction)`, pour qu'une part minuscule
                // reste visible.
                .layout { measurable, constraints ->
                    // Zero sans largeur bornee : la mesure intrinseque du parent passerait
                    // l'infini a `Constraints`, qui plante.
                    val offerte = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
                    val largeur = (offerte * share).roundToInt().coerceIn(0, offerte)
                    val placeable = measurable.measure(constraints.copy(minWidth = largeur, maxWidth = largeur))
                    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                }
                .clip(RoundedCornerShape(BarHeight / 2))
                .background(palette.base),
        )
    }
}

/** Trois points : assez pour se voir sous une étiquette, trop peu pour se lire. */
private val BarHeight: Dp = 3.dp

private const val TRACK_ALPHA = 0.18f
