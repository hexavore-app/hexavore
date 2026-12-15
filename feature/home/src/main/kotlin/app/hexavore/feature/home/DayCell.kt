package app.hexavore.feature.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.component.MacroSegmentRing
import app.hexavore.core.designsystem.component.NoticeDot
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.nutrition.Macro
import app.hexavore.domain.usecase.CalendarDay
import java.time.LocalDate

/**
 * Une journée dans le calendrier : notée, un anneau rempli selon l'objectif ; sans saisie,
 * aucun anneau (pas un anneau vide) ; à venir, en retrait et inerte. Elle prend la place
 * que `CalendarPane` lui donne.
 */
@Composable
internal fun DayCell(
    date: LocalDate,
    state: CalendarUiState,
    /** La place que la cellule occupe ; l'anneau tient dedans. */
    footprint: Dp,
    selected: LocalDate?,
    /** La veille vide, les jours sauvés par un joker. */
    marks: CalendarMarks,
    onOpenDay: (LocalDate) -> Unit,
) {
    val future = state.isFuture(date)
    val day = state.days[date]
    // `null` veut dire aujourd'hui : un ecran ouvert la nuit ne reste pas sur la veille.
    val shown = date == (selected ?: state.today)
    val flagged = marks.flagYesterday && date == state.today.minusDays(1)
    val frozen = day == null && date in marks.frozen
    // Seulement sur un jour revolu : la soiree peut encore defaire la journee.
    val parfaite = day?.perfect == true && date.isBefore(state.today)

    Box(
        contentAlignment = Alignment.TopEnd,
        modifier = Modifier
            // La place calculee par `CalendarPane`, hauteur bornee.
            .size(width = footprint, height = cellHeight(footprint))
            // Un jour a venir n'est pas cliquable.
            .let { base -> if (future) base else base.clickable { onOpenDay(date) } },
    ) {
        SelectedDisc(shown = shown, diameter = cellHeight(footprint))
        GoldenHalo(visible = parfaite, diameter = ringDiameter(footprint) + HALO_GAP * 2)

        MacroSegmentRing(
            modifier = Modifier.align(Alignment.Center),
            progress = day.progress(),
            diameter = ringDiameter(footprint),
            contentDescription = stringResource(date.labelOf(day, future, parfaite, frozen), date.dayOfMonth),
            center = {
                Text(
                    text = date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        future -> MaterialTheme.colorScheme.outline
                        // Le jour affiche.
                        shown -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = if (shown) FontWeight.Bold else null,
                )
            },
        )

        if (frozen) {
            FrostMark(ringDiameter(footprint), frosting = date in marks.frosting, onFrosted = marks.onFrosted)
        }

        if (flagged) {
            NoticeDot(
                label = stringResource(R.string.notice_yesterday_empty),
                modifier = Modifier.align(Alignment.TopEnd),
            )
        }
    }
}

/**
 * Le cercle d'or d'une journée tenue de bout en bout, tracé autour de l'anneau et non à sa
 * place : les six teintes restent lisibles.
 */
@Composable
private fun BoxScope.GoldenHalo(visible: Boolean, diameter: Dp) {
    if (!visible) return
    val or = NeonTheme.gold

    Canvas(modifier = Modifier.align(Alignment.Center).size(diameter)) {
        val trait = HALO_STROKE.toPx()
        drawCircle(color = or, radius = (size.minDimension - trait) / 2f, style = Stroke(width = trait))
    }
}

/**
 * Le disque du jour regardé, sous son anneau : il grandit ou se rétracte sur place, et
 * l'œil lit un déplacement.
 */
@Composable
private fun BoxScope.SelectedDisc(shown: Boolean, diameter: Dp) {
    val taille by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(NeonTheme.motion.gaugeValueMillis),
        label = "pastille du jour regarde",
    )
    if (taille <= 0f) return

    Box(
        modifier = Modifier
            .align(Alignment.Center)
            .size(diameter)
            .graphicsLayer {
                scaleX = taille
                scaleY = taille
                alpha = taille
            }
            .background(
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = DISC_ALPHA),
                shape = CircleShape,
            ),
    )
}

/** Assez pour se voir contre le fond, trop peu pour concurrencer l'anneau qu'il porte. */
private const val DISC_ALPHA = 0.14f

/** Ce que le lecteur d'écran annonce, y compris la journée parfaite. */
private fun LocalDate.labelOf(day: CalendarDay?, future: Boolean, perfect: Boolean, frozen: Boolean): Int = when {
    future -> R.string.calendar_day_future_a11y
    frozen -> R.string.calendar_day_frozen_a11y
    day == null -> R.string.calendar_day_empty_a11y
    perfect -> R.string.calendar_day_perfect_a11y
    else -> R.string.calendar_day_a11y
}

/**
 * Ce que l'anneau remplit, macro par macro. Vide sans journée ou sans objectif : rien à
 * comparer.
 */
internal fun CalendarDay?.progress(): Map<Macro, Float> {
    val goal = this?.goal ?: return emptyMap()
    return Macro.entries.associateWith { macro ->
        val target = goal[macro]
        if (target <= 0.0) 0f else (totals[macro].value / target).toFloat()
    }
}

/** Ce qui sépare le cercle d'or de l'anneau des six couleurs. */
private val HALO_GAP: Dp = Spacing.xs

/** Assez épais pour se voir à quarante millimètres, assez fin pour ne pas faire un anneau de plus. */
private val HALO_STROKE: Dp = 2.dp
