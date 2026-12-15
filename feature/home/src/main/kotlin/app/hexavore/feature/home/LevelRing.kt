package app.hexavore.feature.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.component.GrowthArt
import app.hexavore.core.designsystem.component.growthDescription
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.domain.progress.Growth
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Progress
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Le niveau en anneau dans la barre du haut, aujourd'hui seulement (un niveau au-dessus
 * d'une vieille journée laisserait croire qu'il en parle). Ce qui pousse au centre : le
 * numéro est dans la progression, et dans le libellé. En `primary` : une teinte de macro
 * ferait croire à un septième compteur.
 *
 * Un gain de points se joue avec le halo ([RingMotion]) : la jauge avance, des étincelles
 * partent de sa pointe, et l'anneau éclate quand un niveau passe. Jusque-là, il montre le
 * niveau d'avant.
 */
@Composable
internal fun LevelRing(
    progress: Progress,
    kind: GrowthKind,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    ring: RingMotion = remember { RingMotion() },
    gain: PointsGain? = null,
) {
    val level = ring.level(progress.level, gain)
    val stage = Growth.stageOf(level)
    val days = progress.streaks.logging
    val label = stringResource(
        R.string.home_level_a11y,
        level.number,
        pluralStringResource(R.plurals.home_streak_days, days, days),
        growthDescription(kind, stage, progress.vitality),
    )

    // Hors gain, la jauge glisse encore : le progres se voit arriver.
    val rest by animateFloatAsState(
        targetValue = progress.level.fraction.coerceIn(0f, 1f),
        animationSpec = tween(NeonTheme.motion.gaugeValueMillis),
        label = "niveau",
    )
    val track = MaterialTheme.colorScheme.outline
    val ink = MaterialTheme.colorScheme.primary
    val measurer = rememberTextMeasurer()
    val chipStyle = MaterialTheme.typography.labelLarge.copy(color = ink, fontWeight = FontWeight.Bold)
    val chip = remember(ring.streak, chipStyle) { ring.streak?.let { measurer.measure(it.toString(), chipStyle) } }

    Box(
        modifier = modifier
            // 48 dp au toucher, 44 dp au dessin.
            .minimumInteractiveComponentSize()
            .size(RingSize)
            .onGloballyPositioned {
                ring.center = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f)
            }
            // Avant le rognage : les etincelles sortent de l'anneau.
            .ringSparks(ring, ink, core = MaterialTheme.colorScheme.onSurface)
            .streakChip(ring, chip, ink)
            .graphicsLayer {
                val swell = RingSparks.burstScale(ring.burst.value)
                scaleX = swell
                scaleY = swell
            }
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onOpen)
            // `semantics` et non `clearAndSetSemantics`, qui effacerait l'action de
            // `clickable`.
            .semantics(mergeDescendants = true) { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Gauge(fraction = ring.fraction(rest, gain), track = track, ink = ink)
        GrowthArt(
            kind = kind,
            stage = stage,
            vitality = progress.vitality,
            modifier = Modifier.size(ArtSize),
            vigour = ring.vigour(gain),
        )
    }
}

/** Le rail sur tout le tour, et la jauge depuis le haut, dans le sens des aiguilles. */
@Composable
private fun Gauge(fraction: Float, track: Color, ink: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val stroke = Thickness.toPx()
        val inset = stroke / 2f
        val box = Size(size.width - stroke, size.height - stroke)

        drawArc(
            color = track,
            startAngle = 0f,
            sweepAngle = FULL_TURN,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = box,
            style = Stroke(width = stroke),
        )
        drawArc(
            color = ink,
            startAngle = TOP,
            sweepAngle = FULL_TURN * fraction,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = box,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

/**
 * Les étincelles du gain, nées à la pointe de la jauge et lancées vers l'extérieur ; puis,
 * à l'éclat, une couronne qui part de tout le tour.
 */
private fun Modifier.ringSparks(ring: RingMotion, ink: Color, core: Color): Modifier = drawBehind {
    val radius = size.minDimension / 2f
    // Le milieu du trait, ou court la jauge.
    val inset = Thickness.toPx() / 2f
    val reach = SparkReach.toPx()
    val dot = SparkRadius.toPx()
    val start = ringFraction(ring.leg.start)
    val end = ringFraction(ring.leg.endInclusive)
    val points = ring.points
    if (points != null) {
        val time = ring.legTime.value
        repeat(RingSparks.COUNT) { index ->
            val spark = RingSparks.at(index, time, start, end) ?: return@repeat
            val born = (spark.turn * FULL_TURN + TOP) * DEGREES
            val heading = born + spark.spread * FULL_TURN * DEGREES
            val from = center + Offset(cos(born) * radius, sin(born) * radius)
            val travel = reach * spark.reach * spark.travel
            drawCircle(ink, dot, from + Offset(cos(heading) * travel, sin(heading) * travel), alpha = spark.alpha)
        }
        // La pointe de la jauge s'allume le temps qu'elle avance.
        val tip = (ringFraction(points) * FULL_TURN + TOP) * DEGREES
        val glow = RingSparks.tipGlow(time)
        val at = center + Offset(cos(tip) * (radius - inset), sin(tip) * (radius - inset))
        drawCircle(ink, TipRadius.toPx(), at, alpha = glow * TIP_HALO_ALPHA)
        drawCircle(core, dot, at, alpha = glow)
    }
    val burst = ring.burst.value
    if (burst > 0f) {
        repeat(BURST_SPARKS) { index ->
            val angle = index * 2f * PI.toFloat() / BURST_SPARKS
            val distance = radius + reach * BURST_REACH * burst
            drawCircle(ink, dot, center + Offset(cos(angle) * distance, sin(angle) * distance), alpha = 1f - burst)
        }
    }
}

/** La taille des pastilles du calendrier : la barre du haut porte déjà des cibles de ce gabarit. */
private val RingSize: Dp = 44.dp

private val Thickness: Dp = 4.dp

/** Le dessin tient dans l'anneau, sans toucher la jauge. */
private val ArtSize: Dp = 34.dp

private const val FULL_TURN = 360f

/** Midi sur un cadran : `drawArc` compte depuis trois heures. */
private const val TOP = -90f

/** Jusqu'où une étincelle s'écarte de l'anneau, et sa taille. */
private val SparkReach: Dp = 18.dp
private val SparkRadius: Dp = 2.dp

/** Le halo de la pointe, qui déborde du trait. */
private val TipRadius: Dp = 6.dp
private const val TIP_HALO_ALPHA = 0.45f

/** L'éclat : douze étincelles, lancées deux fois plus loin. */
private const val BURST_SPARKS = 12
private const val BURST_REACH = 2f

private const val DEGREES = (PI / 180).toFloat()
