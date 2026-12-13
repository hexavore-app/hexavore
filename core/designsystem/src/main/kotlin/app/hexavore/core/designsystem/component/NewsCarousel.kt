package app.hexavore.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.hexavore.core.designsystem.R
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.opening.Novelty
import app.hexavore.domain.progress.GrowthKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * La girouette : les nouveautés d'une mise à jour, une page chacune, en plein écran. « Passer »
 * dès la première page, le geste retour aussi ; « C'est parti » sur la dernière. Toutes les
 * issues ferment de la même façon : on ne la revoit que depuis « À propos ».
 *
 * La page de [Novelty.GROWTH] est le choix lui-même : toucher l'arbre ou le cristal le règle
 * ([onChoose]) et tourne la page. Passer sans choisir garde ce qui est déjà là.
 *
 * Les dessins sont tracés ici ou empruntés à l'application, jamais des captures : ils
 * suivent le thème et la langue.
 *
 * @param stage l'étape de ce qui pousse, pour montrer les deux au même point.
 * @param chosen ce qui pousse aujourd'hui, marqué ; `null` tant que rien n'a été choisi.
 */
@Composable
fun NewsCarousel(
    novelties: List<Novelty>,
    stage: Int,
    chosen: GrowthKind?,
    onChoose: (GrowthKind) -> Unit,
    onClose: () -> Unit,
) {
    if (novelties.isEmpty()) return
    val pager = rememberPagerState { novelties.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == novelties.lastIndex

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        EdgeToEdgeDialogWindow(darkBackground = MaterialTheme.colorScheme.background.luminance() < HALF)
        Surface(
            modifier = Modifier.fillMaxSize().testTag(NewsCarouselTags.CAROUSEL),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(Spacing.screenMargin),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = TopRowHeight),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.ds_news_label, novelties.last().release),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (!last) {
                        TextButton(onClick = onClose, modifier = Modifier.testTag(NewsCarouselTags.SKIP)) {
                            Text(stringResource(R.string.ds_news_skip))
                        }
                    }
                }

                HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
                    NoveltyPage(
                        novelty = novelties[page],
                        growth = GrowthPick(stage, chosen) { kind ->
                            onChoose(kind)
                            scope.turn(pager, novelties.lastIndex, onClose)
                        },
                    )
                }

                if (novelties.size > 1) Dots(count = novelties.size, current = pager.currentPage)
                Spacer(Modifier.height(Spacing.lg))
                NeonButton(
                    text = stringResource(if (last) R.string.ds_news_done else R.string.ds_news_next),
                    onClick = { scope.turn(pager, novelties.lastIndex, onClose) },
                    macro = novelties[pager.currentPage].macro,
                    style = NeonButtonStyle.FILLED,
                    modifier = Modifier.fillMaxWidth().testTag(NewsCarouselTags.FORWARD),
                )
            }
        }
    }
}

/** Les repères des tests. */
object NewsCarouselTags {
    const val CAROUSEL = "news_carousel"
    const val SKIP = "news_carousel_skip"

    /** « Suivant », puis « C'est parti » sur la dernière page. */
    const val FORWARD = "news_carousel_forward"

    /** Une carte de ce qui pousse, par sorte. */
    fun growth(kind: GrowthKind): String = "news_carousel_growth_${kind.name.lowercase()}"
}

/** Ce que la page de ce qui pousse montre, et ce que toucher une carte fait. */
internal class GrowthPick(val stage: Int, val chosen: GrowthKind?, val onChoose: (GrowthKind) -> Unit)

/** La page suivante, ou la fin sur la dernière. */
private fun CoroutineScope.turn(pager: PagerState, lastIndex: Int, onClose: () -> Unit) {
    if (pager.currentPage >= lastIndex) onClose() else launch { pager.animateScrollToPage(pager.currentPage + 1) }
}

/**
 * Une page : le dessin, toujours à la même hauteur, puis le titre et le texte, dans le tiers
 * haut de l'écran. Elle défile si la police est très grande.
 */
@Composable
private fun NoveltyPage(novelty: Novelty, growth: GrowthPick) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.sm, vertical = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        Box(
            modifier = Modifier.widthIn(max = TextWidth).heightIn(min = ArtHeight),
            contentAlignment = Alignment.Center,
        ) {
            Art(novelty, growth)
        }
        Column(
            modifier = Modifier.widthIn(max = TextWidth),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                text = stringResource(novelty.title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            NoveltyBody(novelty)
        }
    }
}

@Composable
private fun Dots(count: Int, current: Int) {
    val position = stringResource(R.string.ds_news_page, current + 1, count)
    val on = MaterialTheme.colorScheme.onSurface
    val off = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Spacing.md)
            .clearAndSetSemantics { contentDescription = position },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally),
    ) {
        repeat(count) { index ->
            Box(modifier = Modifier.size(DotSize).background(if (index == current) on else off, CircleShape))
        }
    }
}

/** En deçà, le fond est sombre et les icônes des barres passent en clair. */
private const val HALF = 0.5f

private val TopRowHeight: Dp = 48.dp
internal val TextWidth: Dp = 420.dp
private val ArtHeight: Dp = 200.dp
private val DotSize: Dp = 8.dp
