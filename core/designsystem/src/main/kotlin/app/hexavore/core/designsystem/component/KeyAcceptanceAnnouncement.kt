package app.hexavore.core.designsystem.component

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.R
import app.hexavore.domain.ai.AcceptedKey

/**
 * Dit une fois, sur l'écran où l'on revient (accueil ou réglages), qu'une clé vient d'être
 * acceptée, et ce qui devient possible (photo et texte, ou texte seul).
 *
 * Durée longue avec une croix. Elle ne chasse pas la barre en cours, qui peut rattraper une
 * suppression. Le modèle est prévenu dans un `finally` : le prévenir d'abord changerait la
 * clé de l'effet et annulerait l'affichage.
 */
@Composable
fun AnnounceKeyAcceptance(accepted: AcceptedKey?, host: SnackbarHostState, onShown: () -> Unit) {
    val message = accepted?.let {
        stringResource(if (it.vision) R.string.ds_ai_key_accepted else R.string.ds_ai_key_accepted_text_only)
    }

    LaunchedEffect(accepted) {
        if (message == null) return@LaunchedEffect
        try {
            host.showSnackbar(message = message, withDismissAction = true, duration = SnackbarDuration.Long)
        } finally {
            onShown()
        }
    }
}
