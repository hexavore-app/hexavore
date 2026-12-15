package app.hexavore.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.DesignSystemTestTags
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.core.designsystem.theme.Timing
import app.hexavore.domain.nutrition.Macro
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Ce qui passe à l'écran quand un palier tombe ou qu'un niveau monte : un événement, que
 * la lueur continue des jauges ne sait pas marquer.
 *
 * Elle dure deux secondes, et un toucher la passe. Elle vibre une fois, si le système le
 * permet. Si l'appareil demande moins de mouvement, l'animation disparaît et le texte reste
 * [Timing.CELEBRATION_READING_MILLIS]. Les particules prennent les six couleurs de macro,
 * jamais une septième, et partent de [origin] (dans la racine) s'il est donné, sinon du
 * centre. [art], s'il y en a, se pose au-dessus du texte.
 */
@Composable
fun Celebration(
    title: String,
    subtitle: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    art: (@Composable () -> Unit)? = null,
    origin: Offset? = null,
) {
    val millis = NeonTheme.motion.celebrationMillis
    val finished = rememberUpdatedState(onDone)
    val haptics = LocalHapticFeedback.current

    // Une seule fois : un double toucher sauterait la celebration suivante.
    val done = remember { mutableStateOf(false) }
    val finish = {
        if (!done.value) {
            done.value = true
            finished.value()
        }
    }

    // Une seule progression pour tout, pour finir ensemble.
    val run = remember { Animatable(0f) }

    // Relancee par titre et sous-titre : plusieurs paliers partagent un titre.
    LaunchedEffect(title, subtitle) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        run.snapTo(0f)
        val length = celebrationMillis(millis)
        if (millis > 0) {
            run.animateTo(1f, tween(durationMillis = length.toInt(), easing = LinearEasing))
        } else {
            // Ni gerbe ni fondu : le texte seul, le temps de le lire.
            delay(length)
        }
        finish()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(DesignSystemTestTags.CELEBRATION)
            .pointerInput(Unit) { detectTapGestures { finish() } },
        contentAlignment = Alignment.Center,
    ) {
        if (millis > 0) Sparks(progress = run.value, origin = origin)

        Message(title, subtitle, art, progress = run.value)
    }
}

/** Le titre et ce qu'il fête, qui montent et s'effacent ; dits au lecteur d'écran. */
@Composable
private fun Message(title: String, subtitle: String, art: (@Composable () -> Unit)?, progress: Float) {
    val veil = MaterialTheme.colorScheme.background.copy(alpha = VEIL_ALPHA)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.xl)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .graphicsLayer {
                translationY = -progress * RISE.toPx()
                alpha = if (progress > FADE_FROM) (1f - progress) / (1f - FADE_FROM) else 1f
            }
            // Un voile doux : le texte passe sur les traits de l'accueil.
            .drawBehind {
                val reach = maxOf(size.width, size.height) * VEIL_REACH
                val brush = Brush.radialGradient(
                    0f to veil,
                    VEIL_SOLID to veil,
                    1f to veil.copy(alpha = 0f),
                    center = center,
                    radius = reach,
                )
                drawCircle(brush, reach)
            },
    ) {
        art?.invoke()
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** La durée de `Motion` ; sans animations, le temps de lire. */
internal fun celebrationMillis(motionMillis: Int): Long =
    if (motionMillis > 0) motionMillis.toLong() else Timing.CELEBRATION_READING_MILLIS

/**
 * Les particules, tirées une fois avec une graine fixe (sinon elles vibrent), qui
 * s'écartent, ralentissent et s'effacent.
 */
@Composable
private fun Sparks(progress: Float, origin: Offset?) {
    val macros = NeonTheme.macros
    val seeds = remember {
        val random = Random(SEED)
        List(SPARK_COUNT) { index ->
            Spark(
                angle = random.nextFloat() * TWO_PI,
                distance = MIN_TRAVEL + (MAX_TRAVEL - MIN_TRAVEL) * random.nextFloat(),
                color = index % SIX,
            )
        }
    }

    // Ou tombe le canevas dans la racine : l'origine y est donnee, le canevas a ses marges.
    var placed by remember { mutableStateOf(Offset.Zero) }
    Canvas(modifier = Modifier.fillMaxSize().onGloballyPositioned { placed = it.positionInRoot() }) {
        val center = origin?.minus(placed) ?: Offset(size.width / 2f, size.height / 2f)
        val eased = 1f - (1f - progress) * (1f - progress)
        val fade = (1f - progress).coerceIn(0f, 1f)

        seeds.forEach { spark ->
            val travel = spark.distance.toPx() * eased
            drawCircle(
                color = macros[Macro.entries[spark.color]].base.copy(alpha = fade),
                radius = SparkRadius.toPx(),
                center = center + Offset(cos(spark.angle) * travel, sin(spark.angle) * travel),
            )
        }
    }
}

/** Une particule : sa direction, sa distance, et laquelle des six teintes elle porte. */
private data class Spark(val angle: Float, val distance: Dp, val color: Int)

private const val SPARK_COUNT = 40

/** Fixe : la même gerbe se rejoue à l'identique, y compris sur une capture. */
private const val SEED = 6

private const val SIX = 6

private const val TWO_PI = 6.2831855f

/** Le voile sous le texte : presque opaque, et jusqu'où il porte. */
private const val VEIL_ALPHA = 0.9f
private const val VEIL_REACH = 0.7f

/** La part du voile qui reste pleine avant de s'effacer. */
private const val VEIL_SOLID = 0.5f

/** La fraction de l'animation à partir de laquelle le texte s'efface. */
private const val FADE_FROM = 0.6f

private val MIN_TRAVEL: Dp = 90.dp
private val MAX_TRAVEL: Dp = 340.dp
private val SparkRadius: Dp = 4.dp
private val RISE: Dp = 12.dp
