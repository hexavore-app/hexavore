package app.hexavore.feature.weight

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import java.time.LocalDate

/**
 * Remonter en tête quand une pesée plus récente entre et que la liste était lue depuis le
 * haut : sinon la liste garde sa première ligne par clé, et la pesée rendue par « Annuler »
 * reste hors de vue.
 */
internal fun keepsNewestInView(shownNewest: LocalDate?, newest: LocalDate?, atTop: Boolean): Boolean =
    atTop && shownNewest != null && newest != null && newest > shownNewest

/**
 * L'état de la liste des pesées ([keepsNewestInView]). La demande de défilement précède la
 * mesure qui insère la ligne.
 */
@Composable
internal fun rememberJournalListState(newest: LocalDate?): LazyListState {
    val listState = rememberLazyListState()
    val shown = remember { mutableStateOf(newest) }

    SideEffect {
        val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        if (keepsNewestInView(shown.value, newest, atTop)) listState.requestScrollToItem(0)
        shown.value = newest
    }
    return listState
}
