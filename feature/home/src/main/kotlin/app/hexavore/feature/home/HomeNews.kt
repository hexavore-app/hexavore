package app.hexavore.feature.home

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.component.AnnounceKeyAcceptance
import app.hexavore.domain.ai.AcceptedKey
import app.hexavore.domain.diary.NewDish
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Ce que l'accueil annonce une fois : dans sa barre du bas, ou par le halo de l'hexagone
 * pour un plat neuf. Vide par défaut.
 */
@Immutable
data class HomeNews(
    /** Le jour où la dernière copie est partie, tant qu'elle n'a pas été dite. */
    val copiedTo: LocalDate? = null,
    val onCopyShown: () -> Unit = {},
    /** Une clé vient d'être acceptée sur l'écran des clés, ouvert depuis l'accueil. */
    val keyAccepted: AcceptedKey? = null,
    val onKeyAcceptedShown: () -> Unit = {},
    /** Un plat neuf vient d'être noté sur l'écran de validation. */
    val newDish: NewDish? = null,
    val onNewDishShown: () -> Unit = {},
)

/**
 * Les annonces passent par l'hôte de la barre d'annulation, qui les fait attendre leur tour
 * au lieu de chasser une annulation encore possible.
 */
@Composable
internal fun AnnonceLesNouvelles(news: HomeNews, host: SnackbarHostState) {
    AnnounceKeyAcceptance(accepted = news.keyAccepted, host = host, onShown = news.onKeyAcceptedShown)
    AnnonceLaCopie(jour = news.copiedTo, host = host, onShown = news.onCopyShown)
}

/**
 * Dit où la copie est partie, une fois, sans bouton « Voir ». Le modèle est prévenu dans
 * `finally` : avant, la clé de l'effet changerait et l'annulerait.
 */
@Composable
private fun AnnonceLaCopie(jour: LocalDate?, host: SnackbarHostState, onShown: () -> Unit) {
    // Le format long, jour de la semaine compris.
    val formatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL) }
    val libelle = stringResource(R.string.home_dish_copied_to, jour?.format(formatter).orEmpty())

    LaunchedEffect(jour) {
        if (jour == null) return@LaunchedEffect
        try {
            host.showSnackbar(libelle)
        } finally {
            onShown()
        }
    }
}
