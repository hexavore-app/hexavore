package app.hexavore.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.hexavore.core.designsystem.component.CopyDateDialog
import app.hexavore.core.designsystem.component.DishPhoto
import app.hexavore.core.designsystem.component.PhotoViewer
import app.hexavore.core.designsystem.component.PhotoViewerAction
import app.hexavore.core.designsystem.component.SourceBadge
import app.hexavore.core.designsystem.component.dishTitleText
import app.hexavore.core.designsystem.component.menuEntry
import app.hexavore.core.designsystem.theme.NeonTheme
import app.hexavore.core.designsystem.theme.Radius
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.appearance.DishDisplayStyle
import app.hexavore.domain.diary.DishSummary
import app.hexavore.domain.diary.FoodEntry
import app.hexavore.domain.diary.PhotoFile
import app.hexavore.domain.goal.DailyGoal
import app.hexavore.domain.nutrition.Macro
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

/** Les plats de la journée, du plus ancien au plus récent, chacun avec son nom. */
@Composable
internal fun DishList(
    content: HomeUiState.Content,
    style: DishDisplayStyle,
    actions: HomeActions,
    favoriteNameTaken: Boolean,
    onDismissFavoriteError: () -> Unit,
    /** Le jour de l'horloge, descendu jusqu'ici : une seule source pour « aujourd'hui ». */
    today: LocalDate,
    /** Le halo, qui désigne le plat neuf à illuminer. */
    halo: HaloState = remember { HaloState() },
) {
    val timeFormatter = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) }
    val summary = content.summary

    val fold = tween<IntSize>(NeonTheme.motion.dishFoldMillis)
    val fade = tween<Float>(NeonTheme.motion.dishFoldMillis)

    // L'ecart est dans chaque plat, pas entre eux : un plat replie ne laisse pas de trou.
    Column {
        rememberFoldingDishes(summary.date, summary.dishes).forEachIndexed { index, folding ->
            val dish = folding.dish
            key(dish.dish.id) {
                AnimatedVisibility(
                    visibleState = folding.state,
                    enter = expandVertically(fold) + fadeIn(fade),
                    exit = shrinkVertically(fold) + fadeOut(fade),
                ) {
                    DishBlock(
                        summary = dish,
                        zone = summary.zone,
                        goal = summary.goal,
                        style = style,
                        timeFormatter = timeFormatter,
                        actions = actions,
                        favoriteNameTaken = favoriteNameTaken,
                        onDismissFavoriteError = onDismissFavoriteError,
                        photo = content.photos[dish.dish.id],
                        today = today,
                        modifier = Modifier
                            .padding(top = if (index > 0) Spacing.xl else 0.dp)
                            .freshDishGlow(halo, dish.dish.id),
                    )
                }
            }
        }
    }
}

/**
 * Un plat. Il est entier la cible tactile : ses lignes se corrigent ensemble. Aucun
 * balayage : l'horizontal change de jour.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
@Suppress("LongParameterList")
private fun DishBlock(
    summary: DishSummary,
    zone: ZoneId,
    goal: DailyGoal?,
    style: DishDisplayStyle,
    timeFormatter: DateTimeFormatter,
    actions: HomeActions,
    favoriteNameTaken: Boolean,
    onDismissFavoriteError: () -> Unit,
    photo: PhotoFile?,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf<DishAsk?>(null) }
    val favorite = summary.dish.favoriteId != null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(HomeTestTags.dish(summary.dish.id))
            // Aucun rognage : les coins coupaient la pastille et le total.
            .minimumInteractiveComponentSize()
            .combinedClickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.home_dish_edit),
                onLongClickLabel = stringResource(R.string.home_dish_menu),
                onLongClick = { menuOpen = true },
                onClick = { actions.onEditDish(summary.dish.id) },
            ),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        DishMenu(
            expanded = menuOpen,
            favorite = favorite,
            onDismiss = { menuOpen = false },
            onEdit = { actions.onEditDish(summary.dish.id) },
            onCopy = { asked = DishAsk.COPY },
            onDelete = { asked = DishAsk.DELETE },
            // Retirer ne demande pas de nom.
            onToggleFavorite = {
                if (favorite) actions.onToggleFavorite(summary.dish, null) else asked = DishAsk.NAME
            },
        )
        DishDialogs(
            summary = summary,
            actions = actions,
            asked = asked,
            onAsked = { asked = it },
            favoriteNameTaken = favoriteNameTaken,
            onDismissFavoriteError = onDismissFavoriteError,
            today = today,
        )
        // La vignette seulement si elle existe.
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            photo?.let { DishThumbnail(it, onEdit = { actions.onEditDish(summary.dish.id) }) }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                DishHeader(summary, zone, goal, timeFormatter)
                // Le trait va avec les lignes d'aliments.
                if (style == DishDisplayStyle.DETAILED) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    summary.entries.forEach { entry -> EntryRow(entry = entry) }
                }
                DishMacros(summary, goal)
            }
        }
    }
}

/**
 * La photo d'un plat : un appui l'ouvre en grand. Elle ne se change que dans le plat, où
 * Annuler protège le geste ; le seul bouton y mène.
 */
@Composable
private fun DishThumbnail(photo: PhotoFile, onEdit: () -> Unit) {
    var viewing by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf<Rect?>(null) }
    val description = stringResource(R.string.home_dish_photo)

    DishPhoto(
        path = photo.path,
        contentDescription = description,
        modifier = Modifier
            .size(ThumbnailSize)
            .onGloballyPositioned { origin = it.boundsInWindow() }
            .clip(RoundedCornerShape(Radius.card))
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.home_dish_photo_open)) {
                viewing = true
            },
    )

    if (viewing) {
        PhotoViewer(
            path = photo.path,
            contentDescription = description,
            onDismiss = { viewing = false },
            origin = origin,
        ) {
            PhotoViewerAction(
                label = stringResource(R.string.home_dish_photo_edit),
                onClick = {
                    viewing = false
                    onEdit()
                },
            ) { Icon(Icons.Filled.Edit, contentDescription = null) }
        }
    }
}

/** Assez pour reconnaitre une assiette, assez peu pour que le titre reste le sujet. */
private val ThumbnailSize: Dp = 56.dp

/** Laquelle des trois questions du plat est posée, ou aucune. */
private enum class DishAsk { NAME, COPY, DELETE }

/**
 * Les trois boîtes du plat (favori, copie, suppression), sous un seul état : elles ne
 * s'ouvrent pas ensemble.
 */
@Composable
@Suppress("LongParameterList")
private fun DishDialogs(
    summary: DishSummary,
    actions: HomeActions,
    asked: DishAsk?,
    onAsked: (DishAsk?) -> Unit,
    favoriteNameTaken: Boolean,
    onDismissFavoriteError: () -> Unit,
    today: LocalDate,
) {
    val favorite = summary.dish.favoriteId != null

    // Se referme quand le plat porte son favori : l'ecriture a abouti.
    LaunchedEffect(favorite) {
        if (favorite && asked == DishAsk.NAME) onAsked(null)
    }

    when (asked) {
        DishAsk.NAME -> FavoriteNameDialog(
            // Le titre du plat comme nom propose.
            proposal = dishTitleText(summary.title),
            nameTaken = favoriteNameTaken,
            onConfirm = { actions.onToggleFavorite(summary.dish, it) },
            onDismiss = {
                onAsked(null)
                onDismissFavoriteError()
            },
        )

        // Le meme calendrier que l'ecran de saisie, jour du plat preselectionne.
        DishAsk.COPY -> CopyDateDialog(
            today = today,
            source = summary.dish.date,
            onPick = {
                onAsked(null)
                actions.onCopyDish(summary.dish.id, it)
            },
            onDismiss = { onAsked(null) },
        )

        DishAsk.DELETE -> DeleteDishConfirmation(
            lines = summary.entries.size,
            onConfirm = {
                onAsked(null)
                actions.onDeleteDish(summary.dish)
            },
            onDismiss = { onAsked(null) },
        )

        null -> Unit
    }
}

/** Le titre du plat, sa pastille de source, son heure et son total. */
@Composable
private fun DishHeader(summary: DishSummary, zone: ZoneId, goal: DailyGoal?, timeFormatter: DateTimeFormatter) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.Bottom,
    ) {
        SourceBadge(source = summary.dish.source)
        Text(
            text = dishTitleText(summary.title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = timeFormatter.format(summary.dish.loggedAt.atZone(zone)),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Shared(macro = Macro.CALORIES, share = summary.share(Macro.CALORIES, goal)) {
            Text(
                text = stringResource(R.string.home_dish_kcal, summary.totals[Macro.CALORIES].value.roundToInt()),
                style = MaterialTheme.typography.labelLarge,
                color = NeonTheme.macros[Macro.CALORIES].base,
            )
        }
    }
}

/** Le menu de l'appui long : modifier, copier, mettre en favori, supprimer (en dernier). */
@Composable
@Suppress("LongParameterList")
private fun DishMenu(
    expanded: Boolean,
    favorite: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            modifier = Modifier.menuEntry(),
            text = { Text(stringResource(R.string.home_dish_menu_edit)) },
            onClick = {
                onDismiss()
                onEdit()
            },
        )
        DropdownMenuItem(
            modifier = Modifier.menuEntry(),
            text = { Text(stringResource(R.string.home_dish_menu_copy)) },
            onClick = {
                onDismiss()
                onCopy()
            },
        )
        DropdownMenuItem(
            modifier = Modifier.menuEntry(),
            text = {
                Text(
                    stringResource(
                        if (favorite) R.string.home_dish_menu_unfavorite else R.string.home_dish_menu_favorite,
                    ),
                )
            },
            onClick = {
                onDismiss()
                onToggleFavorite()
            },
        )
        DropdownMenuItem(
            modifier = Modifier.menuEntry(),
            text = { Text(stringResource(R.string.home_dish_menu_delete)) },
            onClick = {
                onDismiss()
                onDelete()
            },
        )
    }
}

/** La confirmation avant de supprimer un plat entier, avec le nombre de lignes. */
@Composable
private fun DeleteDishConfirmation(lines: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.home_dish_delete_title)) },
        text = { Text(pluralStringResource(R.plurals.home_dish_delete_body, lines, lines)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.home_dish_delete_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.home_dish_delete_cancel)) }
        },
    )
}

private val DishSummary.entries: List<FoodEntry> get() = dish.entries

/** Une ligne d'aliment, sans clic propre, dite en une phrase. */
@Composable
private fun EntryRow(entry: FoodEntry) {
    val kcal = entry.macros.kcal.roundToInt()
    val description = pluralStringResource(
        R.plurals.home_entry_a11y,
        kcal,
        entry.displayName,
        formatGrams(entry.quantity),
        entry.unit,
        kcal,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = entry.displayName,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.home_entry_quantity, formatGrams(entry.quantity), entry.unit),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.home_entry_kcal, entry.macros.kcal.roundToInt()),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
