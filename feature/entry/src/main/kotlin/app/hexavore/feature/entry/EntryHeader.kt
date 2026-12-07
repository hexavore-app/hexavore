package app.hexavore.feature.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.component.CopyDateDialog
import app.hexavore.core.designsystem.component.CopyGlyph
import app.hexavore.core.designsystem.component.DraftTextField
import app.hexavore.core.designsystem.component.NeonChip
import app.hexavore.core.designsystem.component.SourceBadge
import app.hexavore.core.designsystem.component.dishTitleText
import app.hexavore.core.designsystem.component.momentLabel
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.diary.DishTitle
import app.hexavore.domain.diary.MealMoment
import java.time.format.DateTimeFormatter

/**
 * Le haut d'une validation : de quoi il s'agit (plat neuf, modifié, favori réécrit) et où
 * cela ira.
 */

@Composable
internal fun DraftHeader(state: EntryUiState.Content, actions: EntryActions, dateFormatter: DateTimeFormatter) {
    val titre = dishTitleText(DishTitle.Moment(state.form.moment, rank = 1))

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    when {
                        state.editingFavorite -> R.string.entry_title_favorite
                        state.form.dishId == null -> R.string.entry_title_new
                        else -> R.string.entry_title_edit
                    },
                ),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            HeaderActions(state, actions, titre)
        }

        // Un favori porte deja son nom : pas de titre.
        if (!state.editingFavorite) {
            DishTitleField(state, actions, titre)
        }

        state.favoriteProposal?.let { proposal ->
            FavoriteNameDialog(
                proposal = proposal,
                nameTaken = state.favoriteNameTaken,
                onConfirm = actions.onFavorite,
                // Refermer remet tout a zero, refus compris.
                onDismiss = actions.onDismissNaming,
            )
        }
        SourceAndDay(state, dateFormatter)
    }
}

/** Les deux gestes du coin, faits à une proposition : la signaler, la retenir. */
@Composable
private fun HeaderActions(state: EntryUiState.Content, actions: EntryActions, titre: String) {
    val context = LocalContext.current
    var asked by remember { mutableStateOf<HeaderAsk?>(null) }

    // Les libelles se lisent ici : le ViewModel ne connait pas de ressources.
    val sujet = stringResource(R.string.entry_report_subject)
    val corps = stringResource(R.string.entry_report_body)

    HeaderDialogs(state, actions, sujet, corps, asked) { asked = it }

    Row(verticalAlignment = Alignment.CenterVertically) {
        // Copier et supprimer seulement sur un plat deja ecrit.
        if (state.form.dishId != null) {
            IconButton(onClick = { asked = HeaderAsk.COPY }) {
                // Deux feuilles superposees : l'icone dit « recopier », pas « choisir une
                // date ».
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                    CopyGlyph(contentDescription = stringResource(R.string.entry_copy))
                }
            }
            IconButton(onClick = { asked = HeaderAsk.DELETE }) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.entry_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // Le signalement seulement sur une proposition d'un modele.
        if (state.reportable) {
            IconButton(onClick = { asked = HeaderAsk.REPORT }) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = stringResource(R.string.entry_report),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // L'etoile seulement sur un brouillon enregistrable.
        if (state.favoritable) {
            FavoriteStar(
                favorite = state.favorite,
                onToggle = {
                    if (state.favorite) {
                        actions.onUnfavorite()
                    } else {
                        actions.onNaming(state.form.title ?: titre) { base, rank ->
                            context.getString(R.string.entry_title_ranked, base, rank)
                        }
                    }
                },
            )
        }
    }
}

/** Laquelle des trois questions est posée, ou aucune. */
internal enum class HeaderAsk { COPY, DELETE, REPORT }

/** Les boîtes des trois gestes : un seul état, elles ne s'ouvrent pas ensemble. */
@Composable
private fun HeaderDialogs(
    state: EntryUiState.Content,
    actions: EntryActions,
    subject: String,
    body: String,
    asked: HeaderAsk?,
    onAsked: (HeaderAsk?) -> Unit,
) {
    when (asked) {
        HeaderAsk.COPY -> CopyDateDialog(
            // Aujourd'hui, limite du calendrier, et non la date du plat.
            today = state.today ?: state.form.date,
            source = state.form.date,
            onPick = {
                onAsked(null)
                actions.onCopyTo(it)
            },
            onDismiss = { onAsked(null) },
        )

        HeaderAsk.DELETE -> DeleteDishDialog(
            onConfirm = {
                onAsked(null)
                actions.onDelete()
            },
            onDismiss = { onAsked(null) },
        )

        HeaderAsk.REPORT -> ReportDialog(
            onConfirm = {
                onAsked(null)
                actions.onReport(subject, body)
            },
            onDismiss = { onAsked(null) },
        )

        null -> Unit
    }
}

/**
 * Le nom du plat et les quatre moments qui le proposent. Le nom du moment s'affiche sans
 * s'enregistrer. Une pastille remplace le titre (un dîner noté le lendemain matin). Le
 * champ, non contrôlé, est recréé à chaque pastille et seulement là, pour ne pas déplacer
 * le curseur.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DishTitleField(state: EntryUiState.Content, actions: EntryActions, moment: String) {
    var generation by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        key(generation) {
            DraftTextField(
                initial = state.form.title ?: moment,
                onValueChange = actions.onTitle,
                label = stringResource(R.string.entry_dish_title),
                modifier = Modifier.fillMaxWidth(),
                maxLines = TITLE_LINES,
            )
        }

        // `FlowRow` : les quatre libelles font 329 dp, et un ecran de 360 dp en offre 328.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            MealMoment.entries.forEach { moment ->
                NeonChip(
                    label = momentLabel(moment),
                    selected = state.form.moment == moment && state.form.title == null,
                    onClick = {
                        actions.onMoment(moment)
                        generation++
                    },
                )
            }
        }
    }
}

/** Un titre tient sur deux lignes : « Poke bowl saumon avocat » n'est pas un cas rare. */
private const val TITLE_LINES = 2

/** La source et le jour visé, la date mise en avant quand ce n'est pas aujourd'hui. */
@Composable
private fun SourceAndDay(state: EntryUiState.Content, dateFormatter: DateTimeFormatter) {
    val jour = state.otherDay

    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SourceBadge(source = state.form.source)
        Text(
            text = when (jour) {
                null -> dateFormatter.format(state.form.date)
                else -> stringResource(R.string.entry_other_day, dateFormatter.format(jour))
            },
            style = when (jour) {
                null -> MaterialTheme.typography.labelSmall
                else -> MaterialTheme.typography.bodyMedium
            },
            color = when (jour) {
                null -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}
