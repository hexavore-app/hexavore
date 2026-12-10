package app.hexavore.feature.entry

import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import app.hexavore.domain.diary.DraftLineId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * « Enregistrer » avec un champ manquant : l'écran marque la ligne, y défile et nomme ce
 * qui manque. La marque reste jusqu'au prochain appui.
 */
@Composable
internal fun rememberMissingFieldGuide(
    lines: List<EntryFormLine>,
    listState: LazyListState,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
    onFlag: (DraftLineId?) -> Unit,
): () -> Unit {
    val labels = MissingField.entries.associateWith { stringResource(it.labelRes) }

    return remember(lines, listState, snackbarHostState, scope, labels) {
        {
            val index = lines.indexOfFirst { it.missing != null }
            val line = lines.getOrNull(index)
            onFlag(line?.id)

            scope.launch {
                if (index >= 0) listState.animateScrollToItem(index + HEADER_ITEMS)

                // Une seule barre a la fois.
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(missingMessage(line, labels))
            }
        }
    }
}

/** Le message qui nomme ce qui manque, et sur quel aliment. */
private fun missingMessage(line: EntryFormLine?, labels: Map<MissingField, String>): String {
    val missing = line?.missing ?: return labels.getValue(MissingField.NAME)
    val label = labels.getValue(missing)
    return if (line.name.isBlank()) label else "$label — ${line.name.trim()}"
}

private val MissingField.labelRes: Int
    @StringRes get() = when (this) {
        MissingField.NAME -> R.string.entry_missing_name
        MissingField.QUANTITY -> R.string.entry_missing_quantity
        MissingField.CALORIES -> R.string.entry_missing_calories
    }

/** Ce qui précède les lignes dans la liste : l'en-tête, et rien d'autre. */
private const val HEADER_ITEMS = 1
