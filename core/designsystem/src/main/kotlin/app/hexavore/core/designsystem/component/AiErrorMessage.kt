package app.hexavore.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.R
import app.hexavore.domain.ai.AiError

/**
 * Ce qu'une issue d'IA dit à l'utilisateur, en une phrase qui dit le geste à faire, jamais
 * un code. Partagé par les modales de capture et le bouton « Tester » des réglages.
 */
@Composable
fun aiErrorMessage(error: AiError): String = stringResource(error.messageRes)

/** La ressource. `NothingRecognized` et `Unparseable` la partagent : le geste est le même. */
val AiError.messageRes: Int
    get() = when (this) {
        AiError.InvalidKey -> R.string.ds_ai_error_invalid_key
        AiError.QuotaExceeded -> R.string.ds_ai_error_quota
        // La phrase dit que la cle est hors de cause.
        AiError.ProviderBusy -> R.string.ds_ai_error_busy
        AiError.NoNetwork -> R.string.ds_ai_error_network
        AiError.Timeout -> R.string.ds_ai_error_timeout
        AiError.VisionUnsupported -> R.string.ds_ai_error_vision
        AiError.NoProviderConfigured -> R.string.ds_ai_error_not_configured
        AiError.Unparseable, AiError.NothingRecognized -> R.string.ds_ai_error_unreadable
        is AiError.Server -> R.string.ds_ai_error_server
    }

/** Ce que le fournisseur reproche, s'il le dit. `null` quand le message nomme déjà le geste. */
val AiError.diagnostic: String?
    get() = (this as? AiError.Server)?.let { listOfNotNull("HTTP ${it.status}", it.detail).joinToString(" · ") }
