package app.hexavore.feature.entry

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Dit où la copie est partie, une fois : sinon rien ne se voit et l'on copie deux fois.
 *
 * Le modèle est prévenu à la fin, dans `finally` : le prévenir avant change la clé de
 * l'effet et annule l'affichage.
 */
@Composable
internal fun AnnonceLaCopie(
    jour: LocalDate?,
    formatter: DateTimeFormatter,
    hote: SnackbarHostState,
    onShown: () -> Unit,
) {
    val libelle = stringResource(R.string.entry_copied_to, jour?.format(formatter).orEmpty())

    LaunchedEffect(jour) {
        if (jour == null) return@LaunchedEffect
        try {
            hote.currentSnackbarData?.dismiss()
            hote.showSnackbar(libelle)
        } finally {
            onShown()
        }
    }
}

/** Dit, une fois, qu'aucune application de courriel ne peut envoyer le signalement. */
@Composable
internal fun AnnonceLEchecDuSignalement(rate: Boolean, hote: SnackbarHostState, onShown: () -> Unit) {
    val libelle = stringResource(R.string.entry_report_no_mail_app)

    LaunchedEffect(rate) {
        if (!rate) return@LaunchedEffect
        try {
            hote.currentSnackbarData?.dismiss()
            hote.showSnackbar(libelle)
        } finally {
            onShown()
        }
    }
}
