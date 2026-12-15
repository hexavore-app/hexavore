package app.hexavore.feature.progress

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.progress.Badge
import app.hexavore.domain.progress.Progress
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Les paliers pris dont la récompense attend : chacun son bouton. Le toucher fait filer les
 * étincelles vers l'anneau, qui monte ; [ClaimMotion] retient d'où elles partent.
 */
@Composable
internal fun ClaimSection(progress: Progress, motion: ClaimMotion, onClaim: (Badge) -> Unit) {
    val waiting = Badge.entries.filter { it in progress.claimable }
    if (waiting.isEmpty()) return
    val gold = NeonTheme.gold
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionTitle(stringResource(R.string.progress_claim_title))
        waiting.forEach { badge ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(ClaimBorder, gold.copy(alpha = CLAIM_BORDER_ALPHA)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Medal(badge, size = ClaimMedalSize)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = badge.label(), style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = stringResource(R.string.progress_reward, badge.reward),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = { onClaim(badge) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = gold,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .claimPulse(gold)
                            .testTag(ProgressTestTags.claim(badge))
                            .onGloballyPositioned {
                                motion.buttons[badge] = it.positionInRoot() +
                                    Offset(it.size.width / 2f, it.size.height / 2f)
                            },
                    ) {
                        Text(text = stringResource(R.string.progress_claim))
                    }
                }
            }
        }
    }
}

/**
 * Une récompense qui attend respire : une lueur dorée monte autour du bouton et redescend,
 * en boucle, tant qu'on ne l'a pas récupérée. Rien quand l'appareil coupe les animations.
 */
private fun Modifier.claimPulse(glow: Color): Modifier = composed {
    val period = NeonTheme.motion.claimPulseMillis
    if (period == 0) return@composed this
    val breath by rememberInfiniteTransition(label = "recompense").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(period, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "lueur",
    )
    drawBehind {
        // Des couches de plus en plus larges et pales : une lueur, pas un cerne.
        repeat(PULSE_LAYERS) { layer ->
            val spread = PulseSpread.toPx() * breath * (layer + 1) / PULSE_LAYERS
            drawRoundRect(
                color = glow,
                topLeft = Offset(-spread, -spread),
                size = Size(size.width + 2 * spread, size.height + 2 * spread),
                cornerRadius = CornerRadius(size.height / 2f + spread),
                alpha = PULSE_ALPHA * breath / PULSE_LAYERS,
            )
        }
    }
}

/**
 * Le prochain palier de chaque famille, avec ce qui le débloque et, pour les familles
 * chiffrées, où l'on en est. Une famille toute prise n'a plus de carte.
 */
@Composable
internal fun NextSection(progress: Progress) {
    val next = Badge.Family.entries.mapNotNull { progress.nextIn(it) }
    if (next.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionTitle(stringResource(R.string.progress_next_title))
        next.forEach { badge -> NextCard(badge, progress) }
    }
}

@Composable
private fun NextCard(badge: Badge, progress: Progress) {
    val ink = badge.family.ink()
    val name = badge.label()
    val hint = badge.hintLabel()
    val numbered = badge.family != Badge.Family.DISCOVERY
    val done = progress.towards(badge)
    val trailing = if (numbered) {
        stringResource(R.string.progress_towards, done, badge.threshold)
    } else {
        stringResource(R.string.progress_reward, badge.reward)
    }
    val spoken = if (numbered) {
        "$name. $hint. " + stringResource(R.string.progress_towards_a11y, done, badge.threshold)
    } else {
        "$name. $hint"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(ProgressTestTags.open(badge))
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FamilyGlyph(badge.family, ink, size = NextGlyphSize)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(text = name, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (numbered) {
                    LinearProgressIndicator(
                        progress = { done.toFloat() / badge.threshold },
                        color = ink,
                        trackColor = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.fillMaxWidth().height(BarHeight),
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                }
            }
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * La vitrine : les médailles des paliers pris et récupérés, cinq par rang, dans l'ordre des
 * familles. Chacune dit son nom et sa date au lecteur d'écran.
 */
@Composable
internal fun Showcase(progress: Progress) {
    val earned = Badge.entries.filter { it in progress && it !in progress.claimable }
    if (earned.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionTitle(pluralStringResource(R.plurals.progress_showcase, earned.size, earned.size))
        earned.chunked(PER_ROW).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                row.forEach { badge ->
                    val spoken = badge.label() + ". " +
                        stringResource(R.string.progress_badge_on, progress.unlocked.getValue(badge).format())
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .testTag(ProgressTestTags.taken(badge))
                            .semantics { contentDescription = spoken },
                        contentAlignment = Alignment.Center,
                    ) { Medal(badge, size = ShowcaseMedalSize) }
                }
                // Le dernier rang garde la largeur des autres.
                repeat(PER_ROW - row.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * La médaille d'un palier : un hexagone dans la teinte de sa famille, le seuil écrit dedans
 * ou, pour une découverte, son étoile. La teinte ne distingue jamais seule.
 */
@Composable
private fun Medal(badge: Badge, size: Dp) {
    val ink = MaterialTheme.colorScheme.onPrimary
    Surface(shape = HexagonShape, color = badge.family.ink(), modifier = Modifier.size(size).clearAndSetSemantics { }) {
        Box(contentAlignment = Alignment.Center) {
            if (badge.family == Badge.Family.DISCOVERY) {
                FamilyGlyph(badge.family, ink, size = size / 2)
            } else {
                Text(text = badge.threshold.toString(), style = MaterialTheme.typography.labelLarge, color = ink)
            }
        }
    }
}

/** L'hexagone debout, comme celui des macros. */
private val HexagonShape = GenericShape { size, _ ->
    moveTo(size.width / 2f, 0f)
    lineTo(size.width, size.height * QUARTER)
    lineTo(size.width, size.height * (1f - QUARTER))
    lineTo(size.width / 2f, size.height)
    lineTo(0f, size.height * (1f - QUARTER))
    lineTo(0f, size.height * QUARTER)
    close()
}

private fun java.time.LocalDate.format(): String = format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

private const val PER_ROW = 5
private const val PULSE_ALPHA = 0.45f
private const val PULSE_LAYERS = 4
private val PulseSpread: Dp = 8.dp
private const val QUARTER = 0.25f
private const val CLAIM_BORDER_ALPHA = 0.55f
private val ClaimBorder: Dp = 1.dp
private val ClaimMedalSize: Dp = 40.dp
private val ShowcaseMedalSize: Dp = 48.dp
private val NextGlyphSize: Dp = 24.dp
private val BarHeight: Dp = 5.dp
