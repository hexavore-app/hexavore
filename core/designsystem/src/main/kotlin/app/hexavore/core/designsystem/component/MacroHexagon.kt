package app.hexavore.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.preview.NeonPreviews
import app.hexavore.core.designsystem.preview.PreviewSurface
import app.hexavore.core.designsystem.theme.MacroPalette
import app.hexavore.core.designsystem.theme.Motion
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.saturate
import app.hexavore.domain.nutrition.Macro

/**
 * L'hexagone des macros : six quartiers, à sommet plat, les calories en haut puis dans le
 * sens horaire.
 *
 * Le contour est l'objectif ; un dépassement réduit tout le dessin (deux tiers au plafond
 * de 150 %), et ce rétrécissement est le signal. Les six quartiers brillent. Le rayon est
 * proportionnel à la valeur, pas la surface, comme partout.
 */
@Composable
fun MacroHexagon(
    quarters: Map<Macro, MacroQuarter>,
    modifier: Modifier = Modifier,
    selected: Macro? = null,
    label: (Macro) -> String = { "" },
    onSelect: (Macro?) -> Unit = {},
    /** La lueur d'un quartier et le trait d'or, quand l'écran les joue. */
    moments: HexagonMoments? = null,
) {
    val gold = NeonTheme.gold
    val palettes = Macro.entries.associateWith { NeonTheme.macros[it] }
    val outline = MaterialTheme.colorScheme.outline
    val measurer = rememberTextMeasurer()
    // Grasses et de la taille d'un titre : second canal pour le daltonisme.
    val initialStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
    val spec = tween<Float>(durationMillis = NeonTheme.motion.gaugeValueMillis, easing = Motion.GaugeEasing)

    // Le rétrécissement s'anime aussi.
    val fit by animateFloatAsState(
        targetValue = 1f / maxOf(1f, Macro.entries.maxOf { cappedRatio(quarters[it]) }),
        animationSpec = spec,
        label = "ajustement de l hexagone",
    )
    // Non lues ici : lues au dessin, sinon chaque image recompose toute la figure.
    val ratios = Macro.entries.associateWith { macro ->
        animateFloatAsState(cappedRatio(quarters[macro]), spec, label = "quartier ${macro.name}")
    }
    val emphasis = rememberEmphasis(selected, spec)

    // Les initiales de la langue de l'application, les memes que sous les plats.
    val initials = Macro.entries.associateWith { stringResource(it.initialRes) }

    // L'emprise d'une initiale (la plus large des six : « kcal » en anglais), mesuree en
    // composition car la cible tactile en a besoin.
    val labelExtent = initials.values.maxOf { initial ->
        measurer.measure(initial, initialStyle).size.let { maxOf(it.width, it.height) / 2f }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(HEXAGON_ASPECT)
            .quarterTaps(labelExtent, onSelect)
            .quarterActions(label, onSelect),
    ) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(HEXAGON_ASPECT)) {
            val centre = Offset(size.width / 2f, size.height / 2f)
            val place = hexagonZone(size.width, size.height, labelExtent)
            val target = place.radius * fit

            val ratioNow = ratios.mapValues { it.value.value }
            val attention = emphasis.snapshot()

            drawQuarters(centre, target, ratioNow, palettes, attention)

            // Le contour par-dessus : la reference ne doit jamais etre masquee.
            drawPath(hexagonPath(centre, target), outline, style = Stroke(width = OutlineWidth.toPx()))

            drawInitials(centre, place.labelRadius, measurer, initialStyle, initials, palettes, attention)

            moments?.let { moment ->
                drawMoments(
                    moments = moment,
                    centre = centre,
                    outline = target,
                    quarterRadius = { target * ratioNow.getValue(it) * attention.zoom.getValue(it) },
                    palettes = palettes,
                    gold = gold,
                )
            }
        }
    }
}

/**
 * Les six quartiers puis les six lueurs : sinon un voisin recouvre la lueur des arêtes
 * latérales.
 */
private fun DrawScope.drawQuarters(
    centre: Offset,
    radius: Float,
    ratios: Map<Macro, Float>,
    palettes: Map<Macro, MacroPalette>,
    emphasis: Emphasis,
) {
    Macro.entries.forEach { macro ->
        drawQuarter(
            centre = centre,
            radius = radius * ratios.getValue(macro) * emphasis.zoom.getValue(macro),
            axis = macro.axisDegrees,
            palette = palettes.getValue(macro),
            ratio = ratios.getValue(macro),
            dim = emphasis.dim.getValue(macro),
        )
    }

    Macro.entries.forEach { macro ->
        val ratio = ratios.getValue(macro)
        if (ratio <= 0f) return@forEach
        drawQuarterGlow(
            centre = centre,
            radius = radius * ratio * emphasis.zoom.getValue(macro),
            axis = macro.axisDegrees,
            palette = palettes.getValue(macro),
            // La lueur s'eteint avec le quartier.
            intensity = ratio.coerceAtMost(1f) * emphasis.dim.getValue(macro),
        )
    }
}

private const val OVERSHOOT_SATURATION = 0.30f
private const val ZIGZAG_TEETH = 7
private const val ZIGZAG_DEPTH = 0.05f

/** Trois contours de plus en plus larges et pâles, sans `BlurMaskFilter` (rendu logiciel). */
private const val GLOW_LAYERS = 3

private val OutlineWidth: Dp = 2.dp

private val GlowSpread: Dp = GlowRoom / GLOW_LAYERS

/** Plafond de la lueur, pour qu'elle ne déborde pas d'un quartier presque vide. */
private const val GLOW_MAX_FRACTION = 0.12f

/** Un quartier. Tous brillent : la distinction objectif/limite reste dans les barres. */
private fun DrawScope.drawQuarter(
    centre: Offset,
    radius: Float,
    axis: Float,
    palette: MacroPalette,
    ratio: Float,
    dim: Float,
) {
    if (ratio <= 0f) return
    val vive = if (ratio > 1f) palette.base.saturate(OVERSHOOT_SATURATION) else palette.base
    // L'opacite et non un melange : juste dans les deux themes.
    val colour = vive.copy(alpha = vive.alpha * dim)

    drawPath(quarterPath(centre, radius, axis), SolidColor(colour))

    if (ratio >= RATIO_CAP) {
        drawTruncation(centre, radius, axis, colour)
    }
}

/**
 * La lueur sur les trois arêtes, en contour centré : une silhouette élargie derrière
 * n'aurait brillé que sur l'arête extérieure.
 */
private fun DrawScope.drawQuarterGlow(
    centre: Offset,
    radius: Float,
    axis: Float,
    palette: MacroPalette,
    intensity: Float,
) {
    if (palette.glow.alpha == 0f) return
    val path = quarterPath(centre, radius, axis)
    val spread = minOf(GlowSpread.toPx(), radius * GLOW_MAX_FRACTION)

    repeat(GLOW_LAYERS) { layer ->
        val colour = palette.glow.copy(
            alpha = palette.glow.alpha * intensity / (GLOW_LAYERS * (layer + 1)),
        )
        drawPath(
            path = path,
            color = colour,
            style = Stroke(width = spread * (layer + 1) * 2f, join = StrokeJoin.Round, cap = StrokeCap.Round),
        )
    }
}

/** L'arête tronquée en dents de scie : la valeur continue au-delà. */
private fun DrawScope.drawTruncation(centre: Offset, radius: Float, axis: Float, colour: Color) {
    val depth = radius * ZIGZAG_DEPTH
    val path = Path()
    for (tooth in 0..ZIGZAG_TEETH) {
        val fraction = tooth.toFloat() / ZIGZAG_TEETH
        val degrees = axis - HALF_SECTOR + fraction * SECTOR_DEGREES
        val point = pointAt(centre, radius + if (tooth % 2 == 0) depth else -depth, degrees)
        if (tooth == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
    }
    drawPath(path, colour, style = Stroke(width = OutlineWidth.toPx(), cap = StrokeCap.Round))
}

/**
 * Les six initiales, hors de la zone : le second canal pour le daltonisme. Elles restent au
 * rayon de la zone, sans suivre le contour.
 *
 * @param radius le rayon des centres des lettres, calculé par [hexagonFit] depuis l'arête.
 */
private fun DrawScope.drawInitials(
    centre: Offset,
    radius: Float,
    measurer: TextMeasurer,
    style: TextStyle,
    initials: Map<Macro, String>,
    palettes: Map<Macro, MacroPalette>,
    emphasis: Emphasis,
) {
    Macro.entries.forEach { macro ->
        val layout = measurer.measure(initials.getValue(macro), style)
        val anchor = pointAt(centre, radius, macro.axisDegrees)
        val teinte = palettes.getValue(macro).base
        drawText(
            textLayoutResult = layout,
            // La lettre s'eteint avec son quartier mais ne bouge pas.
            color = teinte.copy(alpha = teinte.alpha * emphasis.dim.getValue(macro)),
            topLeft = Offset(anchor.x - layout.size.width / 2f, anchor.y - layout.size.height / 2f),
        )
    }
}

// --- Aperçus -----------------------------------------------------------------

@NeonPreviews
@Composable
private fun MacroHexagonJourneeNormalePreview() {
    PreviewSurface {
        MacroHexagon(
            mapOf(
                Macro.CALORIES to MacroQuarter(0.61f),
                Macro.PROTEIN to MacroQuarter(0.78f),
                Macro.FIBER to MacroQuarter(0.34f),
                Macro.CARBS to MacroQuarter(0.72f),
                Macro.SUGARS to MacroQuarter(0.65f),
                Macro.FAT to MacroQuarter(0.58f),
            ),
        )
    }
}

@NeonPreviews
@Composable
private fun MacroHexagonDepassementPreview() {
    PreviewSurface {
        MacroHexagon(
            mapOf(
                Macro.CALORIES to MacroQuarter(1.12f),
                Macro.PROTEIN to MacroQuarter(0.9f),
                Macro.FIBER to MacroQuarter(0.4f),
                Macro.CARBS to MacroQuarter(1.4f),
                Macro.SUGARS to MacroQuarter(2.3f),
                Macro.FAT to MacroQuarter(0.8f),
            ),
        )
    }
}
