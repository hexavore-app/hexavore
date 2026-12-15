package app.hexavore.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import app.hexavore.domain.progress.Level
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Où en est la jauge de niveau, en points : un `Float`, pour qu'elle glisse d'un point à
 * l'autre. Au seuil d'un niveau, elle est pleine, pas vide : c'est là qu'elle éclate.
 */
fun levelFraction(points: Float): Float {
    val level = Level.of(points.toLong())
    val into = points - Level.thresholdOf(level.number)
    return if (level.pointsToNext <= 0) 1f else (into / level.pointsToNext).coerceIn(0f, 1f)
}

/**
 * Les points que la jauge parcourt : d'une traite dans le même niveau ; jusqu'au seuil
 * puis au-delà quand un niveau passe, avec l'éclat entre les deux. Plusieurs niveaux d'un
 * coup n'éclatent qu'une fois, au dernier seuil.
 */
fun levelLegs(from: Long, to: Long): List<ClosedFloatingPointRange<Float>> {
    val reached = Level.of(to).number
    if (reached <= Level.of(from).number) return listOf(from.toFloat()..to.toFloat())
    val threshold = Level.thresholdOf(reached).toFloat()
    // Juste sous le seuil : `levelFraction` y vaut presque 1, la jauge pleine.
    val full = threshold - FULL_MARGIN
    return listOf(from.toFloat()..full, threshold..to.toFloat())
}

/**
 * La jauge pendant qu'elle avance : ses points montrés, le tronçon en cours pour les
 * étincelles, l'éclat. Lue au dessin.
 */
@Stable
class GaugeMotion {
    var points by mutableStateOf<Float?>(null)
        private set
    internal var leg by mutableStateOf(0f..0f)
    internal val legTime = Animatable(1f)
    val burst = Animatable(0f)

    /** Où en est le tronçon en cours, de 0 à 1 : ce qui l'accompagne s'y cale. */
    val legProgress: Float get() = legTime.value

    /** La fraction à montrer : celle du mouvement, sinon [pending] (un gain pas encore joué), sinon [rest]. */
    fun fraction(rest: Float, pending: Long? = null): Float {
        val shown = points ?: pending?.toFloat()
        return when {
            burst.value > 0f -> 1f
            shown == null -> rest
            else -> levelFraction(shown)
        }
    }

    /** Le niveau à montrer : celui d'avant tant que le gain [pending] n'est pas joué. */
    fun level(rest: Level, pending: Long? = null): Level {
        val shown = points ?: pending?.toFloat() ?: return rest
        return Level.of(shown.toLong())
    }

    /** Un tronçon, la jauge allant de son début à sa fin en [millis]. */
    suspend fun play(leg: ClosedFloatingPointRange<Float>, millis: Int) {
        this.leg = leg
        points = leg.start
        legTime.snapTo(0f)
        legTime.animateTo(1f, tween(millis, easing = LinearEasing)) {
            points = leg.start + (leg.endInclusive - leg.start) * FastOutSlowInEasing.transform(value)
        }
    }

    /** L'éclat au seuil d'un niveau. */
    suspend fun burst(millis: Int) {
        burst.snapTo(0f)
        burst.animateTo(1f, tween(millis, easing = LinearEasing))
        burst.snapTo(0f)
    }

    /** Rend la jauge à la progression : le mouvement est fini. */
    fun rest() {
        points = null
    }

    /**
     * De [from] à [to] : le premier tronçon en [legMillis], puis, si un niveau passe,
     * l'éclat et le reste en [restMillis].
     */
    suspend fun climb(from: Long, to: Long, legMillis: Int, burstMillis: Int, restMillis: Int) {
        val legs = levelLegs(from, to)
        play(legs.first(), legMillis)
        if (legs.size > 1) {
            burst(burstMillis)
            play(legs.last(), restMillis)
        }
    }
}

/** Les mesures d'une jauge : son trait, et jusqu'où vont ses étincelles. */
data class GaugeStyle(val thickness: Dp, val sparkReach: Dp, val sparkRadius: Dp, val tipRadius: Dp)

/** Le rail sur tout le tour, et la jauge depuis le haut, dans le sens des aiguilles. */
@Composable
fun GaugeTrack(fraction: Float, style: GaugeStyle, track: Color, ink: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val stroke = style.thickness.toPx()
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
 * Les étincelles d'un gain, nées à la pointe de la jauge et lancées vers l'extérieur ;
 * puis, à l'éclat, une couronne qui part de tout le tour. À poser avant tout rognage.
 */
fun Modifier.gaugeSparks(motion: GaugeMotion, style: GaugeStyle, ink: Color, core: Color): Modifier = drawBehind {
    val radius = size.minDimension / 2f
    // Le milieu du trait, ou court la jauge.
    val inset = style.thickness.toPx() / 2f
    val reach = style.sparkReach.toPx()
    val dot = style.sparkRadius.toPx()
    val points = motion.points
    if (points != null) {
        val time = motion.legTime.value
        val start = levelFraction(motion.leg.start)
        val end = levelFraction(motion.leg.endInclusive)
        repeat(GaugeSparks.COUNT) { index ->
            val spark = GaugeSparks.at(index, time, start, end) ?: return@repeat
            val born = (spark.turn * FULL_TURN + TOP) * DEGREES
            val heading = born + spark.spread * FULL_TURN * DEGREES
            val from = center + Offset(cos(born) * radius, sin(born) * radius)
            val travel = reach * spark.reach * spark.travel
            drawCircle(ink, dot, from + Offset(cos(heading) * travel, sin(heading) * travel), alpha = spark.alpha)
        }
        // La pointe de la jauge s'allume le temps qu'elle avance.
        val tip = (levelFraction(points) * FULL_TURN + TOP) * DEGREES
        val glow = GaugeSparks.tipGlow(time)
        val at = center + Offset(cos(tip) * (radius - inset), sin(tip) * (radius - inset))
        drawCircle(ink, style.tipRadius.toPx(), at, alpha = glow * TIP_HALO_ALPHA)
        drawCircle(core, dot, at, alpha = glow)
    }
    val burst = motion.burst.value
    if (burst > 0f) {
        repeat(BURST_SPARKS) { index ->
            val angle = index * 2f * PI.toFloat() / BURST_SPARKS
            val distance = radius + reach * BURST_REACH * burst
            drawCircle(ink, dot, center + Offset(cos(angle) * distance, sin(angle) * distance), alpha = 1f - burst)
        }
    }
}

/**
 * Une étincelle de la jauge : où sur le tour elle est née, son écart à la normale (en
 * tour), combien elle s'est écartée (0 à 1, jusqu'à [reach]), son éclat.
 */
data class GaugeSpark(val turn: Float, val spread: Float, val travel: Float, val reach: Float, val alpha: Float)

object GaugeSparks {
    const val COUNT = 14
    private const val BORN_BY = 0.75f
    private const val LIFE = 0.35f

    /** L'éventail : jusqu'à un huitième de tour de part et d'autre de la normale. */
    private const val SPREAD = 0.25f

    /** Les plus courtes vont à 60 % de la portée, les plus longues à 120 %. */
    private const val REACH_MIN = 0.6f
    private const val REACH_SPAN = 0.6f

    /** Le nombre d'or : des écarts bien répartis, sans hasard qui changerait d'une image à l'autre. */
    private const val GOLDEN = 0.618034f
    private const val SILVER = 0.381966f
    private const val HALF = 0.5f
    private const val BURST_SWELL = 0.28f

    /**
     * L'étincelle [index] au temps [t] d'un tronçon, la jauge allant de [from] à [to] tour :
     * née à la pointe, elle s'écarte et s'éteint. `null` avant sa naissance et après.
     */
    fun at(index: Int, t: Float, from: Float, to: Float): GaugeSpark? {
        val born = BORN_BY * index / (COUNT - 1)
        val age = (t - born) / LIFE
        if (age < 0f || age > 1f) return null
        val turn = from + (to - from) * FastOutSlowInEasing.transform(born)
        return GaugeSpark(
            turn = turn,
            spread = SPREAD * ((index * GOLDEN) % 1f - HALF),
            travel = 1f - (1f - age) * (1f - age),
            reach = REACH_MIN + REACH_SPAN * ((index * SILVER) % 1f),
            alpha = 1f - age,
        )
    }

    /** L'éclat de la pointe de la jauge pendant qu'elle avance : monte, puis s'éteint. */
    fun tipGlow(t: Float): Float = sin(PI.toFloat() * t.coerceIn(0f, 1f))

    /** L'éclat : la jauge gonfle puis revient, sur une demi-sinusoïde. */
    fun burstScale(t: Float): Float = 1f + BURST_SWELL * sin(PI.toFloat() * t.coerceIn(0f, 1f))
}

/** Assez pour que la jauge paraisse pleine, sans franchir le seuil. */
private const val FULL_MARGIN = 0.001f

private const val FULL_TURN = 360f

/** Midi sur un cadran : `drawArc` compte depuis trois heures. */
private const val TOP = -90f
private const val DEGREES = (PI / 180.0).toFloat()

private const val TIP_HALO_ALPHA = 0.45f

/** L'éclat : douze étincelles, lancées deux fois plus loin. */
private const val BURST_SPARKS = 12
private const val BURST_REACH = 2f
