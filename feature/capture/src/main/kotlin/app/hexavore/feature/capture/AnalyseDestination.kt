package app.hexavore.feature.capture

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable

/** L'écran d'IA (photo, phrase, ou les deux). L'argument dit seulement par quoi on commence. */
@Serializable
data class AnalyseDestination(
    /**
     * `true` pour ouvrir l'appareil photo à l'arrivée, une seule fois (sinon il se
     * rouvrirait au retour de la prise de vue).
     */
    val shoot: Boolean = false,
)

/**
 * Ouvre l'écran d'IA.
 *
 * @param shoot vrai depuis l'appareil photo de la barre du bas : l'appui est déjà la
 *   demande.
 */
fun NavController.navigateToAnalyse(shoot: Boolean = false) {
    navigate(AnalyseDestination(shoot = shoot))
}

/**
 * Déclare l'écran. Ce que l'analyse produit attend dans le dépôt des propositions (une
 * route ne porte pas cinq lignes) ; [onManual] est la saisie manuelle offerte après un
 * échec.
 */
fun NavGraphBuilder.analyseScreen(onProposal: () -> Unit, onManual: () -> Unit, onClose: () -> Unit) {
    composable<AnalyseDestination> { entry ->
        AnalyseRoute(
            shoot = entry.toRoute<AnalyseDestination>().shoot,
            onProposal = onProposal,
            onManual = onManual,
            onClose = onClose,
        )
    }
}
