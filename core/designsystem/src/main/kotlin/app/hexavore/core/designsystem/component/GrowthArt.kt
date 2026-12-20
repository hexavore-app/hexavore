package app.hexavore.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.R
import app.hexavore.domain.progress.Growth
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Vitality

/**
 * Ce qui pousse, à cette étape et dans cet état. Décoratif : l'appelant dit ce que c'est
 * (son libellé a le contexte, « ton arbre » sur l'accueil, l'étape dans la progression).
 *
 * Les dessins sont des images rendues par `tooling/ce-qui-pousse/dessins.py`, recadrées
 * chacune sur son dessin : une graine se voit encore à la taille d'une icône. Fané, le
 * dessin perd ses couleurs ; en reprise, des étincelles s'y posent.
 */
@Composable
fun GrowthArt(
    kind: GrowthKind,
    stage: Int,
    vitality: Vitality,
    modifier: Modifier = Modifier,
    /**
     * Où en est une reprise jouée sous les yeux, de 0 (encore fané) à 1. L'écran qui la joue
     * le fait avancer ; fané, le dessin l'est quoi qu'il dise.
     */
    vigour: Float = 1f,
) {
    val shown = if (vitality == Vitality.WILTED) 0f else vigour.coerceIn(0f, 1f)
    Box(modifier = modifier) {
        Image(
            painter = painterResource(growthDrawable(kind, stage)),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Fane, il s'affaisse sur sa base ; il se redresse en reprenant.
                    scaleY = WILTED_SLUMP + (1f - WILTED_SLUMP) * shown
                    transformOrigin = BaseCentre
                },
            alpha = WILTED_ALPHA + (1f - WILTED_ALPHA) * shown,
            colorFilter = if (shown < 1f) faded(shown) else null,
        )
        if (vitality == Vitality.RECOVERING) {
            Image(
                painter = painterResource(R.drawable.growth_sparkles),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                alpha = shown,
            )
        }
    }
}

/** Le nom d'une étape, « La cabane » ou « Orbite ». */
@StringRes
fun growthStageName(kind: GrowthKind, stage: Int): Int = when (kind) {
    GrowthKind.PLANT -> PlantNames
    GrowthKind.CRYSTAL -> CrystalNames
}[stage.coerceIn(0, Growth.STAGE_LEVELS.lastIndex)]

/** Ce qui pousse, dit en deux mots : « Ton arbre », « Ton cristal ». */
@StringRes
fun growthKindName(kind: GrowthKind): Int = when (kind) {
    GrowthKind.PLANT -> R.string.ds_growth_plant
    GrowthKind.CRYSTAL -> R.string.ds_growth_crystal
}

/** Ce qui pousse, dit au lecteur d'écran : « Ton arbre : Le nid, qui fane ». */
@Composable
fun growthDescription(kind: GrowthKind, stage: Int, vitality: Vitality): String = stringResource(
    when (vitality) {
        Vitality.FLOURISHING -> R.string.ds_growth_description
        Vitality.WILTED -> R.string.ds_growth_description_wilted
        Vitality.RECOVERING -> R.string.ds_growth_description_recovering
    },
    stringResource(growthKindName(kind)),
    stringResource(growthStageName(kind, stage)),
)

/** Le dessin d'une étape, normal (sans le fanage) : ce qu'une notification peut afficher. */
@DrawableRes
fun growthDrawable(kind: GrowthKind, stage: Int): Int = when (kind) {
    GrowthKind.PLANT -> PlantDrawables
    GrowthKind.CRYSTAL -> CrystalDrawables
}[stage.coerceIn(0, Growth.STAGE_LEVELS.lastIndex)]

private val PlantDrawables = listOf(
    R.drawable.growth_plant_0,
    R.drawable.growth_plant_1,
    R.drawable.growth_plant_2,
    R.drawable.growth_plant_3,
    R.drawable.growth_plant_4,
    R.drawable.growth_plant_5,
    R.drawable.growth_plant_6,
    R.drawable.growth_plant_7,
)

private val CrystalDrawables = listOf(
    R.drawable.growth_crystal_0,
    R.drawable.growth_crystal_1,
    R.drawable.growth_crystal_2,
    R.drawable.growth_crystal_3,
    R.drawable.growth_crystal_4,
    R.drawable.growth_crystal_5,
    R.drawable.growth_crystal_6,
    R.drawable.growth_crystal_7,
)

private val PlantNames = listOf(
    R.string.ds_growth_plant_0,
    R.string.ds_growth_plant_1,
    R.string.ds_growth_plant_2,
    R.string.ds_growth_plant_3,
    R.string.ds_growth_plant_4,
    R.string.ds_growth_plant_5,
    R.string.ds_growth_plant_6,
    R.string.ds_growth_plant_7,
)

private val CrystalNames = listOf(
    R.string.ds_growth_crystal_0,
    R.string.ds_growth_crystal_1,
    R.string.ds_growth_crystal_2,
    R.string.ds_growth_crystal_3,
    R.string.ds_growth_crystal_4,
    R.string.ds_growth_crystal_5,
    R.string.ds_growth_crystal_6,
    R.string.ds_growth_crystal_7,
)

/** Fané : presque gris, et un peu effacé. Le dessin reste reconnaissable. */
/** Les couleurs à mi-chemin entre fané ([shown] à 0) et vif. */
private fun faded(shown: Float): ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply {
        setToSaturation(WILTED_SATURATION + (1f - WILTED_SATURATION) * shown)
    },
)

/** La hauteur d'un dessin fané, affaissé sur sa base. */
private const val WILTED_SLUMP = 0.93f

/** Le milieu du bas du dessin : il s'affaisse sur sa base. */
private val BaseCentre = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 1f)

private const val WILTED_SATURATION = 0.12f

private const val WILTED_ALPHA = 0.6f
