package app.hexavore.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.opening.Novelty
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Joker
import app.hexavore.domain.progress.Vitality
import kotlinx.coroutines.launch

/**
 * La girouette : les nouveautés d'une mise à jour, une page chacune, en plein écran. « Passer »
 * dès la première page, le geste retour aussi ; « C'est parti » sur la dernière. Toutes les
 * issues ferment de la même façon : on ne la revoit que depuis « À propos ».
 *
 * Les dessins sont tracés ici ou empruntés à l'application, jamais des captures : ils
 * suivent le thème et la langue.
 */
@Composable
fun NewsCarousel(novelties: List<Novelty>, onClose: () -> Unit) {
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
                        text = stringResource(R.string.ds_news_label),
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
                    NoveltyPage(novelties[page])
                }

                if (novelties.size > 1) Dots(count = novelties.size, current = pager.currentPage)
                Spacer(Modifier.height(Spacing.lg))
                NeonButton(
                    text = stringResource(if (last) R.string.ds_news_done else R.string.ds_news_next),
                    onClick = {
                        if (last) onClose() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    },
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
}

/** Une page : le dessin, le titre, deux lignes. Elle défile si la police est très grande. */
@Composable
private fun NoveltyPage(novelty: Novelty) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xl, Alignment.CenterVertically),
    ) {
        // Le dessin illustre le titre : le lecteur d'écran lit le titre.
        Box(modifier = Modifier.clearAndSetSemantics {}) { Art(novelty) }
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
            Text(
                text = novelty.body(),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Art(novelty: Novelty) {
    when (novelty) {
        Novelty.GROWTH -> Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            GrowthKind.entries.forEach { kind ->
                GrowthArt(
                    kind = kind,
                    stage = SHOWN_STAGE,
                    vitality = Vitality.FLOURISHING,
                    modifier = Modifier.size(GrowthSize),
                )
            }
        }

        Novelty.JOKERS -> Emblem(novelty.macro) { JokerGlyph(Modifier.size(GlyphSize)) }
        Novelty.AI_REVISION -> Emblem(novelty.macro) { SparkleGlyph(contentDescription = "", size = GlyphSize) }
        Novelty.PHOTOS -> Emblem(novelty.macro) { GalleryGlyph(contentDescription = "", size = GlyphSize) }
        Novelty.PHONE_SWITCH -> Emblem(novelty.macro) { PhonesGlyph(Modifier.size(GlyphSize)) }
    }
}

/** Un disque cerclé de la teinte de la page, le tracé au milieu. */
@Composable
private fun Emblem(macro: Macro, glyph: @Composable () -> Unit) {
    val palette = NeonTheme.macros[macro]
    Box(
        modifier = Modifier
            .size(EmblemSize)
            .background(palette.glow, CircleShape)
            .border(EmblemBorder, palette.base, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides palette.base, content = glyph)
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
            Box(
                modifier = Modifier
                    .size(DotSize)
                    .background(if (index == current) on else off, CircleShape),
            )
        }
    }
}

/** La teinte de chaque page, pour que les cinq ne se ressemblent pas. */
private val Novelty.macro: Macro
    get() = when (this) {
        Novelty.GROWTH -> Macro.FIBER
        Novelty.JOKERS -> Macro.FAT
        Novelty.AI_REVISION -> Macro.CALORIES
        Novelty.PHOTOS -> Macro.PROTEIN
        Novelty.PHONE_SWITCH -> Macro.CARBS
    }

private val Novelty.title: Int
    get() = when (this) {
        Novelty.GROWTH -> R.string.ds_news_growth_title
        Novelty.JOKERS -> R.string.ds_news_jokers_title
        Novelty.AI_REVISION -> R.string.ds_news_ai_title
        Novelty.PHOTOS -> R.string.ds_news_photos_title
        Novelty.PHONE_SWITCH -> R.string.ds_news_phone_title
    }

@Composable
private fun Novelty.body(): String = when (this) {
    Novelty.GROWTH -> stringResource(R.string.ds_news_growth_body)
    Novelty.JOKERS -> stringResource(R.string.ds_news_jokers_body, Joker.EARNED_EVERY)
    Novelty.AI_REVISION -> stringResource(R.string.ds_news_ai_body)
    Novelty.PHOTOS -> stringResource(R.string.ds_news_photos_body)
    Novelty.PHONE_SWITCH -> stringResource(R.string.ds_news_phone_body)
}

/** En deçà, le fond est sombre et les icônes des barres passent en clair. */
private const val HALF = 0.5f

/** Une étape avancée : les deux dessins ont déjà de quoi se reconnaître. */
private const val SHOWN_STAGE = 5

private val TopRowHeight: Dp = 48.dp
private val TextWidth: Dp = 420.dp
private val GrowthSize: Dp = 140.dp
private val EmblemSize: Dp = 168.dp
private val EmblemBorder: Dp = 2.dp
private val GlyphSize: Dp = 88.dp
private val DotSize: Dp = 8.dp
