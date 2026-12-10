package app.hexavore.feature.entry

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay

/**
 * L'ouverture d'un brouillon quand elle tarde : un indicateur après un délai de grâce. Sans
 * délai, il clignoterait à chaque ouverture ; sans indicateur, un fond vide se lit comme
 * une application figée.
 */
@Composable
internal fun DraftOpening() {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(OPENING_GRACE_MILLIS)
        shown = true
    }
    if (!shown) return

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

/** Assez pour qu'une ouverture ordinaire ne fasse rien clignoter, trop peu pour qu'on doute. */
private const val OPENING_GRACE_MILLIS = 400L
