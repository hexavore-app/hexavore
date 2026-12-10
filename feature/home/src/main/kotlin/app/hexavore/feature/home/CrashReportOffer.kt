package app.hexavore.feature.home

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.hexavore.domain.report.CrashReports
import app.hexavore.domain.usecase.ReportCrash
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Ce qu'on propose au lancement qui suit un plantage (pendant le plantage, aucun écran
 * n'est fiable : on n'y écrit que la trace). Accepter ou refuser oublie la trace : la
 * proposition ne revient pas.
 */
@Composable
internal fun CrashReportOffer(viewModel: CrashOfferViewModel = hiltViewModel()) {
    val pending by viewModel.pending.collectAsStateWithLifecycle()
    if (!pending) return

    val subject = stringResource(R.string.crash_subject)
    val intro = stringResource(R.string.crash_intro)

    AlertDialog(
        onDismissRequest = viewModel::onDecline,
        title = { Text(stringResource(R.string.crash_title)) },
        text = { Text(stringResource(R.string.crash_body)) },
        confirmButton = {
            TextButton(onClick = { viewModel.onSend(subject, intro) }) {
                Text(stringResource(R.string.crash_send))
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::onDecline) { Text(stringResource(R.string.crash_decline)) }
        },
    )
}

/**
 * Sait s'il y a quelque chose à proposer. `false` d'abord : la boîte peut arriver un
 * instant après.
 */
@HiltViewModel
class CrashOfferViewModel @Inject constructor(
    private val crashes: CrashReports,
    private val reportCrash: ReportCrash,
) : ViewModel() {
    private val toOffer = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = toOffer.asStateFlow()

    init {
        viewModelScope.launch { toOffer.value = crashes.pending() != null }
    }

    /** Ouvre le courriel et referme la boîte sans attendre. */
    fun onSend(subject: String, intro: String) {
        toOffer.value = false
        viewModelScope.launch { runCatching { reportCrash(subject, intro) } }
    }

    /** Refuser oublie la trace : sans cela, la question reviendrait à chaque lancement. */
    fun onDecline() {
        toOffer.value = false
        viewModelScope.launch { runCatching { crashes.clear() } }
    }
}
