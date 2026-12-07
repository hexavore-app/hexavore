package app.hexavore.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.domain.nutrition.Macro
import kotlin.math.cos
import kotlin.math.sin

// La géométrie de l'hexagone, séparée du tracé.

/** Hauteur d'un hexagone à sommet plat, pour une largeur de 1. */
internal const val SQRT_THREE = 1.7320508f

internal const val HEXAGON_ASPECT = 2f / SQRT_THREE

private const val VERTEX_COUNT = 6

/** Un tour complet divisé par six : l'ouverture d'un quartier. */
internal const val SECTOR_DEGREES = 360f / VERTEX_COUNT

/** Demi-ouverture, de l'axe d'un quartier à l'un de ses deux sommets. */
internal const val HALF_SECTOR = SECTOR_DEGREES / 2f

/**
 * Plafond de représentation : à 150 %, l'hexagone cible garde les deux tiers de sa taille.
 * Sans plafond, une saisie aberrante le réduirait à un point.
 */
internal const val RATIO_CAP = 1.5f

/** Du centre au milieu d'une arête, pour un circumrayon de 1. */
internal const val APOTHEM_RATIO = SQRT_THREE / 2f

/**
 * L'axe de chaque macro, en degrés antihoraires depuis l'est : calories en haut puis sens
 * horaire. Cet ordre sert de second canal partout.
 */
internal val Macro.axisDegrees: Float
    get() = when (this) {
        Macro.CALORIES -> 90f
        Macro.PROTEIN -> 30f
        Macro.FIBER -> 330f
        Macro.CARBS -> 270f
        Macro.SUGARS -> 210f
        Macro.FAT -> 150f
    }

/**
 * Les six macros dans l'ordre du cadran, **déduit** des axes : l'hexagone, les barres et
 * l'anneau du calendrier le suivent tous. L'écart au sommet, ramené à un tour, donne le
 * rang.
 */
val macroDialOrder: List<Macro> =
    Macro.entries.sortedBy { (Macro.CALORIES.axisDegrees - it.axisDegrees + FULL_TURN) % FULL_TURN }

/** Un tour complet, en degrés. */
private const val FULL_TURN = 360f

internal fun cappedRatio(quarter: MacroQuarter?): Float = (quarter?.ratio ?: 0f).coerceIn(0f, RATIO_CAP)

/** Le rayon du contour (sommets) et celui des lettres, posées face aux arêtes. */
internal data class HexagonFit(val radius: Float, val labelRadius: Float)

/**
 * La place dans une zone, lueur et lettres comprises. Les lettres se mesurent depuis les
 * arêtes (`√3/2` du rayon), pas depuis les sommets.
 *
 * La plus serrée de trois contraintes gagne : en hauteur, les lettres du haut et du bas ;
 * en largeur, les sommets latéraux et leur lueur ; et les quatre lettres obliques.
 *
 * @param labelExtent demi-encombrement d'une lettre, la plus grande de ses dimensions.
 */
internal fun hexagonFit(width: Float, height: Float, labelExtent: Float, glow: Float, gap: Float): HexagonFit {
    // Lueur, intervalle, puis le centre de la lettre.
    val margin = glow + gap + labelExtent
    val fromHeight = (height / 2f - margin - labelExtent) / APOTHEM_RATIO
    val fromWidth = width / 2f - glow
    val fromSideLabels = ((width / 2f - labelExtent) / APOTHEM_RATIO - margin) / APOTHEM_RATIO
    val radius = minOf(fromHeight, fromWidth, fromSideLabels).coerceAtLeast(0f)

    return HexagonFit(radius = radius, labelRadius = radius * APOTHEM_RATIO + margin)
}

/** L'ordonnée descend à l'écran : le sinus est soustrait. */
internal fun pointAt(centre: Offset, radius: Float, degrees: Float): Offset {
    val radians = Math.toRadians(degrees.toDouble())
    return Offset(
        x = centre.x + radius * cos(radians).toFloat(),
        y = centre.y - radius * sin(radians).toFloat(),
    )
}

/** Le contour complet, sommets aux multiples de 60° — donc arêtes horizontales en haut et en bas. */
internal fun hexagonPath(centre: Offset, radius: Float): Path = Path().apply {
    val vertices = List(VERTEX_COUNT) { pointAt(centre, radius, it * SECTOR_DEGREES) }
    moveTo(vertices.first().x, vertices.first().y)
    vertices.drop(1).forEach { lineTo(it.x, it.y) }
    close()
}

/** Le triangle d'un quartier : centre, puis les deux sommets qui bordent son arête. */
internal fun quarterPath(centre: Offset, radius: Float, axis: Float): Path = Path().apply {
    val left = pointAt(centre, radius, axis - HALF_SECTOR)
    val right = pointAt(centre, radius, axis + HALF_SECTOR)
    moveTo(centre.x, centre.y)
    lineTo(left.x, left.y)
    lineTo(right.x, right.y)
    close()
}

/** Ce que la lueur déborde vers l'extérieur, et qu'il faut donc réserver. */
internal val GlowRoom: Dp = 12.dp

/** Entre la lueur et la lettre, pour que la seconde ne baigne pas dans la première. */
internal val LabelGap: Dp = 6.dp

/**
 * La place de la figure, lueur et lettres réservées, calculée une fois pour le tracé et
 * pour le doigt.
 */
internal fun Density.hexagonZone(width: Float, height: Float, labelExtent: Float): HexagonFit = hexagonFit(
    width = width,
    height = height,
    labelExtent = labelExtent,
    glow = GlowRoom.toPx(),
    gap = LabelGap.toPx(),
)
