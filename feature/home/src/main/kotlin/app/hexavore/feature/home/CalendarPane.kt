package app.hexavore.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.theme.Spacing
import com.kizitonwose.calendar.compose.VerticalCalendar
import com.kizitonwose.calendar.compose.WeekCalendar
import com.kizitonwose.calendar.compose.rememberCalendarState
import com.kizitonwose.calendar.compose.weekcalendar.rememberWeekCalendarState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * Le calendrier de l'accueil : une semaine qui se déplie en mois, par une poignée (un geste
 * vertical sur le mois appartient à son défilement). Bâti sur des listes paresseuses ; le
 * journal se lit autour du mois affiché.
 */
@Composable
internal fun CalendarPane(
    state: CalendarUiState,
    onOpenDay: (LocalDate) -> Unit,
    onVisibleMonth: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
    /** Le jour affiché par l'écran, marqué d'un cerne. `null` : aujourd'hui. */
    selected: LocalDate? = null,
    /** La veille n'a aucune ligne et porte une pastille. Toujours la veille d'aujourd'hui. */
    flagYesterday: Boolean = false,
    /** Déplié ou non, porté par l'écran : c'est lui qui reçoit le défilement de la page. */
    expanded: Boolean = false,
    onExpandedChange: (Boolean) -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        WeekdayHeader()

        AnimatedVisibility(visible = !expanded, enter = expandVertically(), exit = shrinkVertically()) {
            WeekStrip(state, selected, flagYesterday, onOpenDay)
        }
        AnimatedVisibility(visible = expanded, enter = expandVertically(), exit = shrinkVertically()) {
            MonthPager(state, selected, flagYesterday, onOpenDay, onVisibleMonth)
        }

        ExpandHandle(expanded = expanded, onToggle = { onExpandedChange(!expanded) })
    }
}

/** La semaine sur un `LazyRow`. */
@Composable
private fun WeekStrip(
    state: CalendarUiState,
    selected: LocalDate?,
    flagYesterday: Boolean,
    onOpenDay: (LocalDate) -> Unit,
) {
    val firstDayOfWeek = WeekFields.of(displayedLocale()).firstDayOfWeek
    // Indexe par le premier jour de la semaine : un changement de langue garderait sinon
    // l'ancien.
    val weeks = key(firstDayOfWeek.value) {
        rememberWeekCalendarState(
            // La meme periode que le mois deplie : le glissement peut amener loin en
            // arriere.
            startDate = state.today.minusMonths(MONTHS_BACK),
            endDate = state.today.plusWeeks(1),
            firstVisibleWeekDate = state.today,
            firstDayOfWeek = firstDayOfWeek,
        )
    }

    // Le bandeau suit le jour affiche.
    LaunchedEffect(selected) {
        weeks.animateScrollToWeek(selected ?: state.today)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val place = cellFootprint(maxWidth)
        WeekCalendar(
            state = weeks,
            dayContent = { day -> DayCell(day.date, state, place, selected, flagYesterday, onOpenDay) },
        )
    }
}

/**
 * Les mois sur un `LazyColumn` borné. Le mois visible remonte au modèle, qui relit autour
 * de lui.
 */
@Composable
private fun MonthPager(
    state: CalendarUiState,
    selected: LocalDate?,
    flagYesterday: Boolean,
    onOpenDay: (LocalDate) -> Unit,
    onVisibleMonth: (YearMonth) -> Unit,
) {
    val current = YearMonth.from(state.today)
    val locale = displayedLocale()
    val firstDayOfWeek = WeekFields.of(locale).firstDayOfWeek
    // Meme raison que pour le bandeau : l'etat garde son premier jour.
    val months = key(firstDayOfWeek.value) {
        rememberCalendarState(
            startMonth = current.minusMonths(MONTHS_BACK),
            endMonth = current,
            firstVisibleMonth = current,
            firstDayOfWeek = firstDayOfWeek,
        )
    }

    LaunchedEffect(months) {
        snapshotFlow { months.firstVisibleMonth.yearMonth }
            .filterNotNull()
            .distinctUntilChanged()
            .collect(onVisibleMonth)
    }

    // Le jour affiche reste visible.
    LaunchedEffect(selected) {
        months.animateScrollToMonth(YearMonth.from(selected ?: state.today))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val place = cellFootprint(maxWidth)
        VerticalCalendar(
            state = months,
            modifier = Modifier.heightIn(max = MonthHeight),
            monthHeader = { month ->
                Text(
                    text = month.yearMonth.monthLabel(locale),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = Spacing.sm),
                )
            },
            dayContent = { day -> DayCell(day.date, state, place, selected, flagYesterday, onOpenDay) },
        )
    }
}

/**
 * La place d'une cellule : sept font exactement la largeur. Les marges ne se comptent
 * qu'une fois ([ringDiameter]) : deux comptes rendaient les pastilles ovales (largeur
 * rognée, hauteur intacte).
 */
internal fun cellFootprint(available: Dp): Dp = available / DAYS_PER_WEEK

/** Le diamètre de l'anneau, marges retirées, borné, et jamais plus grand que sa place. */
internal fun ringDiameter(footprint: Dp): Dp =
    (footprint - CellPadding * 2).coerceIn(MinCellDiameter, MaxCellDiameter).coerceAtMost(footprint)

/**
 * La hauteur d'une cellule, bornée : sur une tablette, une cellule carrée prenait tout
 * l'écran.
 */
internal fun cellHeight(footprint: Dp): Dp = footprint.coerceAtMost(MaxCellHeight)

/** L'air autour d'une pastille, de chaque côté, retiré par [ringDiameter] seul. */
internal val CellPadding: Dp = Spacing.xs

/**
 * La poignée qui déplie le calendrier, visible (`onSurfaceVariant`, 7:1), avec un chevron
 * qui dit le sens, et `clickable` : `semantics { onClick }` seul n'installe aucune action
 * au toucher.
 */
@Composable
private fun ExpandHandle(expanded: Boolean, onToggle: () -> Unit) {
    val label = stringResource(if (expanded) R.string.calendar_collapse else R.string.calendar_expand)
    val turn by animateFloatAsState(if (expanded) HALF_TURN else 0f, label = "chevron du calendrier")
    val ink = MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = label }
            .clickable(onClickLabel = label, role = Role.Button, onClick = onToggle)
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { delta ->
                    // Un seul basculement par geste.
                    if (delta > DRAG_THRESHOLD && !expanded) onToggle()
                    if (delta < -DRAG_THRESHOLD && expanded) onToggle()
                },
            )
            .padding(vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = HandleWidth, height = HandleHeight)
                .background(ink, RoundedCornerShape(HandleHeight / 2)),
        )
        Icon(
            imageVector = Icons.Filled.KeyboardArrowDown,
            // La ligne porte deja son libelle.
            contentDescription = null,
            tint = ink,
            modifier = Modifier
                .size(ChevronSize)
                .graphicsLayer { rotationZ = turn },
        )
    }
}

/** Les sept initiales, dans l'ordre de la locale. */
@Composable
private fun WeekdayHeader() {
    val locale = displayedLocale()
    val first = WeekFields.of(locale).firstDayOfWeek
    Row(modifier = Modifier.fillMaxWidth()) {
        for (offset in 0 until DAYS_PER_WEEK) {
            Text(
                text = first.plus(offset.toLong())
                    .getDisplayName(java.time.format.TextStyle.NARROW, locale),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private val MonthHeight: Dp = 320.dp
internal val MinCellDiameter: Dp = 28.dp
internal val MaxCellDiameter: Dp = 48.dp

/** L'anneau le plus grand, et assez d'air autour pour le disque et le cercle d'or. */
internal val MaxCellHeight: Dp = MaxCellDiameter + 16.dp
private val HandleWidth: Dp = 32.dp
private val HandleHeight: Dp = 4.dp
private val ChevronSize: Dp = 18.dp

/** Le chevron pointe vers le bas quand tirer ouvre, vers le haut quand il referme. */
private const val HALF_TURN = 180f

/** En deçà, c'est un tremblement du doigt et non une intention. */
private const val DRAG_THRESHOLD = 8f

private const val DAYS_PER_WEEK = 7

/** Jusqu'où le calendrier, donc le glissement, remonte. */
internal const val MONTHS_BACK = 24L

/** Le mois et l'annee, dans la langue que l'ecran affiche. */
internal fun YearMonth.monthLabel(locale: Locale): String =
    "${month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, locale)} $year"

/**
 * La langue de l'écran, pas `Locale.getDefault()` : initiales et premier jour dans la même
 * langue que les textes.
 */
@Composable
@ReadOnlyComposable
private fun displayedLocale(): Locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
