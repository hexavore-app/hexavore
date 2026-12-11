package app.hexavore.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import app.hexavore.core.designsystem.component.DraftTextField
import app.hexavore.core.designsystem.component.NeonButton
import app.hexavore.core.designsystem.component.NeonButtonAvailability
import app.hexavore.core.designsystem.component.NeonButtonStyle
import app.hexavore.core.designsystem.component.menuEntry
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.ai.AiProvider

/**
 * Le formulaire d'un fournisseur : un champ pour la clé, et trois boutons dans l'ordre
 * d'usage (l'obtenir, la coller, la valider). Valider teste puis enregistre. Remplacer une
 * clé se fait en collant (le champ sélectionne tout au toucher). Le modèle et l'URL,
 * préremplis, sont sous « Réglages avancés ».
 */
@Composable
internal fun ProviderEditor(
    provider: AiProvider,
    form: ProviderForm,
    check: KeyCheck,
    inUse: Boolean,
    actions: AiSettingsActions,
) {
    var advanced by rememberSaveable { mutableStateOf(false) }

    // Saveable : au retour du navigateur, on sait qu'on est parti chercher une cle.
    var wentForKey by rememberSaveable { mutableStateOf(false) }
    var paste by remember { mutableStateOf(PasteState()) }
    val clipboard = LocalClipboardManager.current

    KeyField(form, actions, paste) { paste = paste.copy(nothingToPaste = false) }

    KeyButtons(
        provider = provider,
        emphasis = when {
            form.apiKey.isNotBlank() -> KeyStep.VALIDATE
            wentForKey -> KeyStep.PASTE
            else -> KeyStep.GET
        },
        onGetKey = {
            wentForKey = true
            actions.onGetKey(provider)
        },
        onPaste = {
            // Le presse-papiers lu a l'appui seulement : Android annonce chaque lecture.
            // Les blancs partent.
            val text = clipboard.getText()?.text?.trim().orEmpty()
            paste = if (text.isEmpty()) {
                paste.copy(nothingToPaste = true)
            } else {
                actions.onKey(text)
                PasteState(text = text, count = paste.count + 1)
            }
        },
    )

    if (paste.nothingToPaste) {
        Text(
            text = stringResource(R.string.ai_key_paste_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }

    AdvancedSettings(provider, form, actions, expanded = advanced) { advanced = !advanced }

    Refusal(check)

    ValidateButton(form, check, inUse, actions)
}

/**
 * Ce que « Coller la clé » vient de poser. Le champ ([DraftTextField]) ne relit `initial`
 * qu'en naissant : [count] le fait renaître avec le texte collé.
 */
private data class PasteState(
    val text: String? = null,
    val count: Int = 0,
    /** Le dernier appui n'a rien trouvé à coller. S'efface à la frappe ou au collage suivant. */
    val nothingToPaste: Boolean = false,
)

/** L'étape où l'on en est, et donc le bouton qui doit attirer l'œil. */
private enum class KeyStep { GET, PASTE, VALIDATE }

/**
 * Le champ de la clé : masqué, révélable, tout sélectionné au toucher (on remplace une clé,
 * on ne la corrige pas).
 */
@Composable
private fun KeyField(form: ProviderForm, actions: AiSettingsActions, paste: PasteState, onTyped: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        key(paste.count) {
            DraftTextField(
                initial = paste.text ?: form.apiKey,
                onValueChange = {
                    onTyped()
                    actions.onKey(it)
                },
                label = stringResource(R.string.ai_key_label),
                modifier = Modifier.weight(1f).testTag(SettingsTestTags.AI_KEY),
                visualTransformation = if (form.revealed) VisualTransformation.None else PasswordVisualTransformation(),
                selectAllOnFocus = true,
            )
        }
        Text(
            text = stringResource(if (form.revealed) R.string.ai_hide else R.string.ai_reveal),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier
                .testTag(SettingsTestTags.AI_REVEAL)
                .minimumInteractiveComponentSize()
                .clickable(role = Role.Button, onClick = actions.onReveal)
                .padding(Spacing.sm),
        )
    }
}

/**
 * Obtenir une clé, puis la coller, côte à côte. « Coller » a son bouton : l'appui long sur
 * un champ masqué est le geste qu'on rate. Un seul bouton est plein, celui de l'étape
 * suivante. Sans console unique (relais), « Coller » prend la largeur.
 */
@Composable
private fun KeyButtons(provider: AiProvider, emphasis: KeyStep, onGetKey: () -> Unit, onPaste: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (provider.consoleUrl.isNotEmpty()) {
            NeonButton(
                text = stringResource(R.string.ai_key_get),
                onClick = onGetKey,
                modifier = Modifier.weight(1f).testTag(SettingsTestTags.AI_GET_KEY),
                style = if (emphasis == KeyStep.GET) NeonButtonStyle.FILLED else NeonButtonStyle.OUTLINED,
            )
        }
        NeonButton(
            text = stringResource(R.string.ai_key_paste),
            onClick = onPaste,
            modifier = Modifier.weight(1f).testTag(SettingsTestTags.AI_PASTE),
            style = if (emphasis == KeyStep.PASTE) NeonButtonStyle.FILLED else NeonButtonStyle.OUTLINED,
        )
    }
}

/**
 * Le modèle et l'adresse, sous un dépliant fermé : changer de modèle reste possible quand
 * le sien est saturé.
 */
@Composable
private fun AdvancedSettings(
    provider: AiProvider,
    form: ProviderForm,
    actions: AiSettingsActions,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(SettingsTestTags.AI_ADVANCED)
            .clickable(role = Role.Button, onClick = onToggle)
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.ai_advanced),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Icon(
            imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            // Le libelle est a cote.
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    AnimatedVisibility(visible = expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ModelField(provider, form, actions)

            // Pas d'adresse a regler quand elle est unique.
            if (provider.editableBaseUrl) {
                BaseUrlField(form, actions)
            }
        }
    }
}

/** Le modèle : une liste (pas de faute de frappe) et un champ libre (le modèle sorti hier). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelField(provider: AiProvider, form: ProviderForm, actions: AiSettingsActions) {
    var deroule by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = deroule && provider.suggestedModels.isNotEmpty(),
        onExpandedChange = { deroule = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        DraftTextField(
            initial = form.model,
            onValueChange = actions.onModel,
            label = stringResource(R.string.ai_model_label),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryEditable)
                .fillMaxWidth(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = deroule) },
        )
        ExposedDropdownMenu(expanded = deroule, onDismissRequest = { deroule = false }) {
            provider.suggestedModels.forEach { modele ->
                DropdownMenuItem(
                    modifier = Modifier.menuEntry(),
                    text = { Text(modele) },
                    onClick = {
                        actions.onModel(modele)
                        deroule = false
                    },
                )
            }
        }
    }
}

@Composable
private fun BaseUrlField(form: ProviderForm, actions: AiSettingsActions) {
    DraftTextField(
        initial = form.baseUrl,
        onValueChange = actions.onBaseUrl,
        label = stringResource(R.string.ai_base_url_label),
        modifier = Modifier.fillMaxWidth(),
        keyboardType = KeyboardType.Uri,
    )
}

/** Le refus, sous le champ à corriger, effacé à la première frappe. */
@Composable
private fun Refusal(check: KeyCheck) {
    val refused = check as? KeyCheck.Refused ?: return

    Text(
        text = stringResource(refused.messageRes),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )

    // La reponse du fournisseur, en plus discret, pour diagnostiquer.
    refused.detail?.let {
        Text(
            text = it,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Le bouton d'envoi : « Valider la clé », « Vérification… » ou « Utilisé ». Grisé pendant
 * l'essai, pour ne pas partir deux fois.
 */
@Composable
private fun ValidateButton(form: ProviderForm, check: KeyCheck, inUse: Boolean, actions: AiSettingsActions) {
    val label = when {
        check == KeyCheck.Running -> R.string.ai_validating
        inUse -> R.string.ai_in_use
        else -> R.string.ai_validate
    }

    NeonButton(
        text = stringResource(label),
        onClick = actions.onValidate,
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm).testTag(SettingsTestTags.AI_VALIDATE),
        style = NeonButtonStyle.FILLED,
        availability = when {
            check == KeyCheck.Running || inUse -> NeonButtonAvailability.DISABLED
            form.complete -> NeonButtonAvailability.AVAILABLE
            else -> NeonButtonAvailability.DISABLED
        },
    )
}
