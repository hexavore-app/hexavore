package app.hexavore.feature.weight

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.theme.Timing
import app.hexavore.domain.profile.WeightEntry
import app.hexavore.domain.usecase.TrendPoint
import kotlinx.coroutines.withTimeoutOrNull

internal data class WeighingRemoval(
    /** La pesée qu'on vient de retirer, tant qu'elle se rattrape ; `null` sinon. */
    val pending: WeightEntry? = null,
    val onDelete: (TrendPoint) -> Unit = {},
    val onUndo: () -> Unit = {},
    val onExpired: () -> Unit = {},
)

/**
 * La barre qui rend une pesée retirée, cinq secondes, comme celle d'un plat : délai de
 * `Timing`, affichage indéfini (`SnackbarDuration` n'offre que quatre ou dix secondes).
 */
@Composable
internal fun rememberUndoBar(removal: WeighingRemoval): SnackbarHostState {
    val host = remember { SnackbarHostState() }
    val deleted = stringResource(R.string.weight_deleted)
    val undo = stringResource(R.string.weight_undo)

    LaunchedEffect(removal.pending) {
        if (removal.pending == null) return@LaunchedEffect
        val result = withTimeoutOrNull(Timing.UNDO_WINDOW_MILLIS) {
            host.showSnackbar(message = deleted, actionLabel = undo, duration = SnackbarDuration.Indefinite)
        }
        if (result == SnackbarResult.ActionPerformed) removal.onUndo() else removal.onExpired()
    }

    return host
}
