package app.hexavore.feature.settings

import androidx.compose.runtime.Immutable
import app.hexavore.domain.nutrition.Macro

/**
 * Ce que l'écran « Profil et objectifs » peut déclencher. Une seule sortie pour les
 * réponses du profil ([onForm]).
 */
@Immutable
internal data class ProfileActions(
    /** Le crayon. Seule porte vers la modification, switch de mode compris.
     *
     */
    val onEdit: () -> Unit,
    val onForm: (ProfileForm) -> Unit,
    val onManual: (Boolean) -> Unit,
    val onMacroChange: (Macro, Double?) -> Unit,
    val onSave: () -> Unit,
    val onConfirm: () -> Unit,
    val onDismissConfirmation: () -> Unit,
    val onClose: () -> Unit,
)
