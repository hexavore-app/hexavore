package app.hexavore.feature.home.tour

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.feature.home.R
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Le tour guidé, posé sur l'accueil réel : un voile percé (`BlendMode.Clear` dans une
 * couche hors écran) sur l'élément dont parle la bulle, et la bulle contre lui. Le voile
 * prend tous les appuis sauf ceux de la bulle ; le retour du système sort toujours et vaut
 * « Passer ».
 */
@Composable
internal fun GuidedTour(
    step: TourStep,
    anchors: TourAnchors,
    scroll: ScrollState,
    keyless: Boolean,
    onNext: () -> Unit,
    onConfigureAi: () -> Unit,
    onFinish: () -> Unit,
) {
    // Le retour du systeme congedie le tour : il arrive par l'activite, pas par les
    // pointeurs que le voile intercepte, et reste donc une porte de sortie. `onFinish` : la
    // question ne revient pas.
    BackHandler { onFinish() }

    val cible = step.target?.let { anchors[it] }

    SuitLaCible(step, anchors, scroll, cible != null) { cible }

    // Le voile compte depuis sa place : en paysage, l'encoche l'ecarte de la racine.
    var origine by remember { mutableStateOf(Offset.Zero) }
    val vue = cible?.seenFrom(origine)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { origine = it.positionInRoot() }
            .blockingTaps(),
    ) {
        val hauteur = with(LocalDensity.current) { maxHeight.toPx() }
        val ecart = with(LocalDensity.current) { GAP.toPx() }

        Veil(vue)
        Bubble(
            step = step,
            cadre = BubbleFrame(vue, hauteur, ecart),
            keyless = keyless,
            onNext = onNext,
            onConfigureAi = onConfigureAi,
            onFinish = onFinish,
        )
    }
}

/**
 * Amène la cible au milieu de l'écran et allume le quartier dont parle l'étape. La clé est
 * l'étape (et si une position est connue), pas le rectangle, que le défilement déplace.
 */
@Composable
private fun SuitLaCible(
    step: TourStep,
    anchors: TourAnchors,
    scroll: ScrollState,
    placee: Boolean,
    cible: () -> Rect?,
) {
    val hauteur = with(LocalDensity.current) { LocalConfiguration.current.screenHeightDp.dp.toPx() }

    LaunchedEffect(step, placee) {
        anchors.spotlight = step.macro
        val rect = cible() ?: return@LaunchedEffect
        val ecart = rect.center.y - hauteur / 2f
        if (abs(ecart) > SCROLL_TOLERANCE) scroll.animateScrollBy(ecart)
    }

    // Le quartier eteint quand le tour s'en va.
    DisposableEffect(Unit) {
        onDispose { anchors.spotlight = null }
    }
}

/** En deçà, l'écran est déjà au bon endroit : défiler de trois pixels serait un tic. */
private const val SCROLL_TOLERANCE = 24f

/** Le voile, et le trou de lumière sur ce dont on parle. */
@Composable
private fun Veil(target: Rect?) {
    val scrim = MaterialTheme.colorScheme.scrim
    val marge = with(LocalDensity.current) { HOLE_MARGIN.toPx() }
    val rayon = with(LocalDensity.current) { HOLE_CORNER.toPx() }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            // Hors ecran : sinon `Clear` effacerait l'accueil.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        drawRect(color = scrim, alpha = VEIL_ALPHA)

        target?.let {
            drawRoundRect(
                color = scrim,
                topLeft = Offset(it.left - marge, it.top - marge),
                size = Size(it.width + marge * 2, it.height + marge * 2),
                cornerRadius = CornerRadius(rayon, rayon),
                blendMode = BlendMode.Clear,
            )
        }
    }
}

/**
 * La bulle, à une position absolue bornée entre les marges système. Sa hauteur n'est connue
 * qu'après mesure : une image à zéro, puis le bon placement.
 */
@Composable
private fun Bubble(
    step: TourStep,
    cadre: BubbleFrame,
    keyless: Boolean,
    onNext: () -> Unit,
    onConfigureAi: () -> Unit,
    onFinish: () -> Unit,
) {
    // Jamais remise a zero : `onSizeChanged` ne rappelle que si la taille change, et deux
    // etapes de meme hauteur laissaient zero.
    var mesure by remember { mutableIntStateOf(0) }
    val marges = WindowInsets.systemBars
    val densite = LocalDensity.current
    val haut = marges.getTop(densite).toFloat()
    val bas = marges.getBottom(densite).toFloat()
    val plafond = with(densite) { cadre.placeLibre(haut, bas).toDp() }

    Box(modifier = Modifier.fillMaxSize().padding(horizontal = Spacing.md)) {
        Card(
            modifier = Modifier
                .align(Alignment.TopCenter)
                // Bornee a la place disponible, et defilante au-dela.
                .heightIn(max = plafond)
                .onSizeChanged { mesure = it.height }
                .offset { IntOffset(0, cadre.sommet(mesure, haut, bas).roundToInt()) },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(
                    text = stringResource(step.title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(step.body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Actions(step, keyless, onNext, onConfigureAi, onFinish)
            }
        }
    }
}

/** Où la bulle peut se poser : la cible et la place autour. */
private data class BubbleFrame(val cible: Rect?, val hauteur: Float, val ecart: Float) {
    /** La place qu'une bulle peut occuper au plus : l'écran, ses deux marges retirées. */
    fun placeLibre(haut: Float, bas: Float): Float = (hauteur - haut - bas - ecart * 2).coerceAtLeast(0f)

    /**
     * Le haut de la bulle : du côté qui a de la place, puis ramené dans l'écran. Sans
     * cible, centrée.
     *
     * @param mesure la hauteur mesurée de la bulle, `0` tant qu'elle n'est pas posée.
     */
    fun sommet(mesure: Int, haut: Float, bas: Float): Float {
        val bulle = mesure.toFloat()
        val minimum = haut + ecart
        val maximum = (hauteur - bas - ecart - bulle).coerceAtLeast(minimum)

        val rect = cible ?: return ((hauteur - bulle) / 2f).coerceIn(minimum, maximum)
        val dessous = rect.center.y < hauteur / 2f
        val vise = if (dessous) rect.bottom + ecart else rect.top - ecart - bulle
        return vise.coerceIn(minimum, maximum)
    }
}

/** Les boutons de l'étape. Celle de l'IA offre « Plus tard » en clair. */
@Composable
private fun Actions(
    step: TourStep,
    keyless: Boolean,
    onNext: () -> Unit,
    onConfigureAi: () -> Unit,
    onFinish: () -> Unit,
) {
    val derniere = step.next(keyless) == null

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (step == TourStep.AI) {
            TextButton(onClick = onNext) { Text(stringResource(R.string.tour_later)) }
            Button(onClick = onConfigureAi) { Text(stringResource(R.string.tour_configure)) }
        } else {
            if (!derniere) {
                TextButton(onClick = onFinish) { Text(stringResource(R.string.tour_skip)) }
            }
            Button(onClick = if (derniere) onFinish else onNext) {
                Text(stringResource(if (derniere) R.string.tour_done else R.string.tour_next))
            }
        }
    }
}

/**
 * Le voile retient les gestes sans les consommer.
 *
 * Consommer en passe `Main`, après les boutons de la bulle, annulait leur appui au premier
 * pixel de mouvement : le tour marchait à la souris et sur aucun téléphone. C'est la
 * présence du nœud qui protège l'accueil : Compose s'arrête au premier frère touché, et ce
 * mur couvre tout. `le_voile_retient_ce_qui_est_dessous` le vérifie. La boucle ne fait
 * rien, et c'est le but.
 */
private fun Modifier.blockingTaps(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent()
        }
    }
}

private const val VEIL_ALPHA = 0.82f

/** L'air entre la cible éclairée et le bord de la bulle. */
private val GAP = 12.dp

private val HOLE_MARGIN = 8.dp
private val HOLE_CORNER = 16.dp
