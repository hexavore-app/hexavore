package app.hexavore.feature.settings

import androidx.annotation.StringRes
import app.hexavore.domain.ai.AiProvider

/**
 * Ce que l'écran des fournisseurs montre : une liste écrite contre l'énumération, un seul
 * formulaire ouvert ([open]).
 */
data class AiSettingsUiState(
    val rows: List<ProviderRow> = emptyList(),
    /** Le fournisseur déplié ; le recommandé l'est d'office. */
    val open: AiProvider? = null,
    val form: ProviderForm = ProviderForm(),
    /** Où en est le bouton « Valider la clé ». */
    val check: KeyCheck = KeyCheck.Idle,
    /** Ce que les analyses ont consommé, en bas de l'écran. */
    val usage: List<UsageRow> = emptyList(),
    /**
     * Le fournisseur ouvert est celui qui sert, et son formulaire n'a pas bougé : le bouton
     * dit « Utilisé ».
     */
    val inUse: Boolean = false,
    /**
     * `true` quand la clé vient d'être acceptée et enregistrée : l'écran se referme. La
     * nouvelle part par `KeyAcceptance`.
     */
    val validated: Boolean = false,
)

/**
 * Une ligne de compteur : appels et jetons, sans montant (seule la facture du fournisseur
 * fait foi).
 */
data class UsageRow(val provider: AiProvider, val model: String, val calls: Int, val tokens: Int)

/** Une ligne de la liste : qui, et où il en est. */
data class ProviderRow(
    val provider: AiProvider,
    val configured: Boolean,
    val active: Boolean,
    /** `true` pour un fournisseur écrit mais pas éprouvé sur un vrai compte. */
    val suspended: Boolean = false,
)

/**
 * Le formulaire ouvert. [revealed] montre la clé un instant et retombe en changeant de
 * fournisseur.
 */
data class ProviderForm(
    val apiKey: String = "",
    val model: String = "",
    val baseUrl: String = "",
    val revealed: Boolean = false,
) {
    /**
     * Rien d'incomplet ne part au réseau (un modèle vide rend un `404` qui ressemble à une
     * clé refusée).
     */
    val complete: Boolean get() = apiKey.isNotBlank() && model.isNotBlank() && baseUrl.isNotBlank()
}

/**
 * Où en est la validation. Pas d'état « réussi » : une clé acceptée est enregistrée et
 * l'écran part.
 */
sealed interface KeyCheck {
    data object Idle : KeyCheck

    /** L'appel est parti. Le bouton ne se rappuie pas, et l'écran le montre. */
    data object Running : KeyCheck

    /**
     * Le fournisseur a refusé, rien n'est enregistré. Sous le champ, effacé à la frappe.
     *
     * @param detail la réponse du fournisseur, affichée ici seulement, pour diagnostiquer.
     */
    data class Refused(@StringRes val messageRes: Int, val detail: String? = null) : KeyCheck
}

/** Les gestes de l'écran, rassemblés pour que la composable n'en prenne qu'un. */
data class AiSettingsActions(
    val onOpen: (AiProvider) -> Unit,
    val onKey: (String) -> Unit,
    val onModel: (String) -> Unit,
    val onBaseUrl: (String) -> Unit,
    val onReveal: () -> Unit,
    /** Teste la clé du formulaire, et ne l'enregistre que si le fournisseur l'accepte. */
    val onValidate: () -> Unit,
    /** La nouvelle est partie vers le hub : il n'y a plus rien à consommer. */
    val onValidationShown: () -> Unit,
    /** Ouvre l'écran qui explique comment obtenir une clé chez ce fournisseur. */
    val onGetKey: (AiProvider) -> Unit,
    val onClose: () -> Unit,
)
