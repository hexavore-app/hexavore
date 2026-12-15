package app.hexavore.core.designsystem.theme

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

/**
 * Les durées d'animation, en millisecondes. Une durée écrite dans un composant est un
 * défaut. Lues par `NeonTheme.motion`, qui rend zéro quand l'appareil demande moins de
 * mouvement.
 */
@Immutable
data class Motion(
    /** Variation de la valeur d'une jauge. */
    val gaugeValueMillis: Int,
    /** Ouverture d'une feuille modale. */
    val sheetEnterMillis: Int,
    /** Appui sur un bouton. */
    val buttonPressMillis: Int,
    /** Apparition d'un contenu. */
    val contentEnterMillis: Int,
    /** Décalage appliqué à chaque élément successif d'une apparition. */
    val contentStaggerMillis: Int,
    /** Sortie d'une journée et entrée de sa voisine, au glissement horizontal. */
    val daySwipeMillis: Int,
    /** Le rebond de ce qui pousse, quand on le touche. */
    val growthBounceMillis: Int,
    /**
     * Le halo de l'accueil, quand un nouveau plat vient d'être noté. L'anneau de niveau
     * avance sur le même temps, et la ligne du plat s'illumine aussi longtemps.
     */
    val newDishHaloMillis: Int,
    /** L'anneau de niveau qui éclate quand un niveau passe, avant la célébration. */
    val levelBurstMillis: Int,
    /** La célébration d'un palier ou d'un niveau. */
    val celebrationMillis: Int,
    /** Un quartier qui entre dans sa fourchette luit, une fois. */
    val quarterGlowMillis: Int,
    /** Le trait d'or qui fait le tour de l'hexagone d'une journée devenue parfaite. */
    val perfectTraceMillis: Int,
    /** Un plat supprimé se replie, et revient s'il est rattrapé. */
    val dishFoldMillis: Int,
    /** L'éclair et la coche d'un code lu, avant de quitter le scan. */
    val scanFlashMillis: Int,
    /** Un quartier de l'hexagone d'attente qui s'allume ; il en compte six par tour. */
    val analysisStepMillis: Int,
    /** Une ligne de l'IA qui sort de la photo ; la suivante part [lineStaggerMillis] après. */
    val lineArrivalMillis: Int,
    val lineStaggerMillis: Int,
    /** Le dessin fané qui reprend ses couleurs, au premier plat après une série cassée. */
    val regrowthMillis: Int,
    /** Les objectifs qui comptent jusqu'à leur valeur, à la fin de l'accueil. */
    val goalCountMillis: Int,
    /** La photo qui grandit depuis sa vignette jusqu'au plein écran, et y retourne. */
    val photoOpenMillis: Int,
    /** Les étincelles d'une récompense récupérée filent vers la jauge, qui monte ensuite en [claimClimbMillis]. */
    val claimFlightMillis: Int,
    val claimClimbMillis: Int,
    /** Une récompense qui attend respire : une lueur qui monte et redescend, en boucle. */
    val claimPulseMillis: Int,
) {
    companion object {
        /** Le cadre nominal. */
        val Standard =
            Motion(
                gaugeValueMillis = 400,
                sheetEnterMillis = 300,
                buttonPressMillis = 100,
                contentEnterMillis = 200,
                contentStaggerMillis = 30,
                daySwipeMillis = 200,
                growthBounceMillis = 640,
                newDishHaloMillis = 900,
                levelBurstMillis = 600,
                celebrationMillis = 2000,
                quarterGlowMillis = 700,
                perfectTraceMillis = 1400,
                dishFoldMillis = 300,
                scanFlashMillis = 450,
                analysisStepMillis = 180,
                lineArrivalMillis = 360,
                lineStaggerMillis = 140,
                regrowthMillis = 1200,
                goalCountMillis = 900,
                photoOpenMillis = 320,
                claimFlightMillis = 450,
                claimClimbMillis = 900,
                claimPulseMillis = 1600,
            )

        /** Toutes les durées à zéro : le réglage existe pour des raisons vestibulaires. */
        val None =
            Motion(
                gaugeValueMillis = 0,
                sheetEnterMillis = 0,
                buttonPressMillis = 0,
                contentEnterMillis = 0,
                contentStaggerMillis = 0,
                daySwipeMillis = 0,
                growthBounceMillis = 0,
                newDishHaloMillis = 0,
                levelBurstMillis = 0,
                celebrationMillis = 0,
                quarterGlowMillis = 0,
                perfectTraceMillis = 0,
                dishFoldMillis = 0,
                scanFlashMillis = 0,
                analysisStepMillis = 0,
                lineArrivalMillis = 0,
                lineStaggerMillis = 0,
                regrowthMillis = 0,
                goalCountMillis = 0,
                photoOpenMillis = 0,
                claimFlightMillis = 0,
                claimClimbMillis = 0,
                claimPulseMillis = 0,
            )

        /** Courbe des jauges et des apparitions de contenu. */
        val GaugeEasing: Easing = FastOutSlowInEasing

        /** Courbe d'ouverture des feuilles modales. */
        val DecelerateEasing: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

        /** Courbe des appuis. */
        val PressEasing: Easing = LinearOutSlowInEasing
    }
}

/**
 * Les délais qui ne sont pas des animations, et ne tombent pas à zéro avec [Motion.None] :
 * une fenêtre d'annulation nulle serait une suppression sans recours.
 */
object Timing {
    /**
     * Cinq secondes pour annuler une suppression (`SnackbarDuration.Short` en vaut quatre,
     * `Long` dix).
     */
    const val UNDO_WINDOW_MILLIS: Long = 5_000L

    /** Le temps de lire une célébration quand les animations sont coupées. */
    const val CELEBRATION_READING_MILLIS: Long = 2_500L
}

/** Le jeu de durées selon `ANIMATOR_DURATION_SCALE`. */
@Composable
internal fun rememberMotion(): Motion {
    if (LocalInspectionMode.current) return Motion.Standard
    val context = LocalContext.current
    return remember(context) {
        val scale =
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        if (scale == 0f) Motion.None else Motion.Standard
    }
}
