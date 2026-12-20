package app.hexavore.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.R
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.opening.Novelty
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.progress.Joker
import app.hexavore.domain.progress.Vitality

/** Le dessin d'une page. Celui de ce qui pousse est le choix ; les autres, muets, illustrent le titre. */
@Composable
internal fun Art(novelty: Novelty, growth: GrowthPick) {
    when (novelty) {
        Novelty.GROWTH -> GrowthChoice(growth)
        Novelty.AI_REVISION, Novelty.REMINDERS -> Box(Modifier.clearAndSetSemantics {}) {
            Emblem(novelty.macro, EmblemSize) { SparkleGlyph(contentDescription = "", size = GlyphSize) }
        }

        Novelty.PROGRESS -> Box(Modifier.clearAndSetSemantics {}) {
            Emblem(novelty.macro, EmblemSize) { TrendGlyph(contentDescription = "", size = GlyphSize) }
        }

        Novelty.IMPROVEMENTS -> Row(
            modifier = Modifier.clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Emblem(Macro.FAT, SmallEmblem) { JokerGlyph(Modifier.size(SmallGlyph)) }
            Emblem(Macro.PROTEIN, SmallEmblem) { GalleryGlyph(contentDescription = "", size = SmallGlyph) }
            Emblem(Macro.CARBS, SmallEmblem) { PhonesGlyph(Modifier.size(SmallGlyph)) }
        }
    }
}

/** Les deux cartes, au même point ; celle qui pousse aujourd'hui est cerclée. */
@Composable
private fun GrowthChoice(growth: GrowthPick) {
    var picked by rememberSaveable { mutableStateOf(growth.chosen) }
    Row(modifier = Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        GrowthKind.entries.forEach { kind ->
            val selected = kind == picked
            OutlinedCard(
                border = if (selected) {
                    BorderStroke(SelectedBorder, NeonTheme.macros[Macro.FIBER].base)
                } else {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                },
                modifier = Modifier
                    .weight(1f)
                    .selectable(selected = selected, role = Role.RadioButton) {
                        picked = kind
                        growth.onChoose(kind)
                    }
                    .testTag(NewsCarouselTags.growth(kind)),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(Spacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    GrowthArt(
                        kind = kind,
                        stage = growth.stage,
                        vitality = Vitality.FLOURISHING,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    )
                    Text(text = stringResource(growthKindName(kind)), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

/** Le texte d'une page ; celle des petites améliorations en est une liste. */
@Composable
internal fun NoveltyBody(novelty: Novelty) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    when (novelty) {
        Novelty.GROWTH -> Paragraph(stringResource(R.string.ds_news_growth_body))
        Novelty.AI_REVISION -> Paragraph(stringResource(R.string.ds_news_ai_body))
        Novelty.REMINDERS -> Paragraph(stringResource(R.string.ds_news_reminders_body))
        Novelty.PROGRESS -> Paragraph(stringResource(R.string.ds_news_progress_body))
        Novelty.IMPROVEMENTS -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            listOf(
                R.string.ds_news_more_jokers_lead to stringResource(R.string.ds_news_more_jokers, Joker.EARNED_EVERY),
                R.string.ds_news_more_photos_lead to stringResource(R.string.ds_news_more_photos),
                R.string.ds_news_more_phone_lead to stringResource(R.string.ds_news_more_phone),
            ).forEach { (lead, text) ->
                val leadText = stringResource(lead)
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface),
                        ) {
                            append(leadText)
                        }
                        append(" ")
                        append(text)
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = muted,
                )
            }
        }
    }
}

@Composable
private fun Paragraph(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** Un disque cerclé de la teinte de la page, le tracé au milieu. */
@Composable
private fun Emblem(macro: Macro, size: Dp, glyph: @Composable () -> Unit) {
    val palette = NeonTheme.macros[macro]
    Box(
        modifier = Modifier
            .size(size)
            .background(palette.glow, CircleShape)
            .border(EmblemBorder, palette.base, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides palette.base, content = glyph)
    }
}

/** La teinte de chaque page, pour que les trois ne se ressemblent pas. */
internal val Novelty.macro: Macro
    get() = when (this) {
        Novelty.GROWTH -> Macro.FIBER
        Novelty.AI_REVISION -> Macro.CALORIES
        Novelty.IMPROVEMENTS -> Macro.FAT
        Novelty.REMINDERS -> Macro.PROTEIN
        Novelty.PROGRESS -> Macro.CARBS
    }

internal val Novelty.title: Int
    get() = when (this) {
        Novelty.GROWTH -> R.string.ds_news_growth_title
        Novelty.AI_REVISION -> R.string.ds_news_ai_title
        Novelty.IMPROVEMENTS -> R.string.ds_news_more_title
        Novelty.REMINDERS -> R.string.ds_news_reminders_title
        Novelty.PROGRESS -> R.string.ds_news_progress_title
    }

private val EmblemSize: Dp = 168.dp
private val EmblemBorder: Dp = 2.dp
private val GlyphSize: Dp = 88.dp
private val SmallEmblem: Dp = 88.dp
private val SmallGlyph: Dp = 48.dp
private val SelectedBorder: Dp = 2.dp
