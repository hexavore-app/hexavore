package app.hexavore.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.hexavore.core.designsystem.component.diagnostic
import app.hexavore.core.designsystem.component.messageRes
import app.hexavore.domain.ai.AcceptedKey
import app.hexavore.domain.ai.AiConfiguration
import app.hexavore.domain.ai.AiCredentials
import app.hexavore.domain.ai.AiProbe
import app.hexavore.domain.ai.AiProvider
import app.hexavore.domain.ai.AiSetup
import app.hexavore.domain.ai.AiUsageEntry
import app.hexavore.domain.ai.AiUsageLog
import app.hexavore.domain.ai.ApiKey
import app.hexavore.domain.ai.KeyAcceptance
import app.hexavore.domain.ai.ProbeOutcome
import app.hexavore.domain.ai.ProviderCredentials
import app.hexavore.domain.ai.ProviderStatus
import app.hexavore.domain.notice.KeyRejection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Les fournisseurs proposés (pas ceux en réserve), le gratuit d'abord, déplié à l'arrivée. */
private val OFFERED = AiProvider.entries
    .filter { it.status != ProviderStatus.SUSPENDED }
    .sortedByDescending { it.free }

/**
 * L'écran des fournisseurs d'IA. Ce qu'on tape est un brouillon, ce qui est rangé une
 * configuration. Valider teste puis enregistre, et s'arrête au premier refus.
 */
@HiltViewModel
class AiSettingsViewModel @Inject constructor(
    private val credentials: AiCredentials,
    private val rejection: KeyRejection,
    private val probe: AiProbe,
    private val acceptance: KeyAcceptance,
    usageLog: AiUsageLog,
) : ViewModel() {
    private val editor = MutableStateFlow(Editor())

    /**
     * Ce qui est enregistré, ou `null` tant que le trousseau n'a pas répondu : le champ
     * ([DraftTextField][app.hexavore.core.designsystem.component.DraftTextField]) ne lit sa
     * valeur qu'à sa naissance, et garderait sinon une clé vide. `Eagerly` : l'objet vit le
     * temps de l'écran.
     */
    private val setup: StateFlow<AiSetup?> =
        credentials.observe().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Le compteur, observé : la vérification fait bouger le compteur. */
    private val usage: StateFlow<List<UsageRow>> = usageLog
        .observe()
        .map { entries -> entries.map { it.toRow() } }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val uiState: StateFlow<AiSettingsUiState> =
        combine(setup, editor, usage) { stored, edited, counted ->
            // Rien avant la lecture du trousseau : pas de « aucune cle » qui se dement.
            if (stored == null) return@combine AiSettingsUiState()

            val form = edited.formFor(stored)
            AiSettingsUiState(
                // Les fournisseurs en reserve ne s'affichent pas.
                rows = OFFERED.map {
                    ProviderRow(
                        provider = it,
                        configured = it in stored.credentials,
                        active = it == stored.active,
                        suspended = false,
                    )
                },
                open = edited.open,
                form = form,
                check = edited.check,
                usage = counted,
                // Le fournisseur sert deja et rien n'a bouge.
                inUse = edited.open != null &&
                    edited.open == stored.active &&
                    form.sameValuesAs(stored.formFor(edited.open)),
                validated = edited.validated,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, AiSettingsUiState())

    /** Ouvre un fournisseur, prérempli. Rouvrir le même le referme. */
    fun onOpen(provider: AiProvider) {
        editor.value = if (editor.value.open == provider) Editor(open = null) else Editor(open = provider)
    }

    fun onKey(value: String) = editForm { it.copy(apiKey = value) }

    fun onModel(value: String) = editForm { it.copy(model = value) }

    fun onBaseUrl(value: String) = editForm { it.copy(baseUrl = value) }

    fun onReveal() = editForm { it.copy(revealed = !it.revealed) }

    /**
     * Un appel réel avec le formulaire, puis l'enregistrement, jamais l'inverse : une clé
     * non éprouvée allumerait les boutons d'analyse. Un refus ne laisse rien derrière lui.
     */
    fun onValidate() {
        // Rien ne part sans fournisseur ouvert, trousseau lu et formulaire complet.
        val provider = editor.value.open
        val form = setup.value?.let { editor.value.formFor(it) }
        if (provider == null || form == null || !form.complete) return

        editor.value = editor.value.copy(check = KeyCheck.Running)
        viewModelScope.launch {
            when (val outcome = probe.probe(form.configurationFor(provider))) {
                is ProbeOutcome.Reachable -> keep(provider, form, outcome.vision)
                is ProbeOutcome.Failed ->
                    editor.value = editor.value.copy(
                        check = KeyCheck.Refused(outcome.error.messageRes, outcome.error.diagnostic),
                    )
            }
        }
    }

    /** L'écran s'est refermé : plus rien à consommer. */
    fun onValidationShown() {
        editor.value = editor.value.copy(validated = false)
    }

    /**
     * Range la clé acceptée et annonce la nouvelle, qui s'affichera sur l'écran où l'on
     * revient. La pastille de refus s'éteint.
     */
    private suspend fun keep(provider: AiProvider, form: ProviderForm, vision: Boolean) {
        credentials.save(provider, form.credentials())
        rejection.clear()
        acceptance.announce(AcceptedKey(vision))
        editor.value = editor.value.copy(check = KeyCheck.Idle, validated = true)
    }

    /** Toute frappe efface le refus du dernier essai. */
    private fun editForm(change: (ProviderForm) -> ProviderForm) {
        val current = editor.value
        val stored = setup.value ?: return
        editor.value = current.copy(draft = change(current.formFor(stored)), check = KeyCheck.Idle)
    }
}

/**
 * Le brouillon de l'écran. [draft] est nul tant que personne n'a tapé : l'affichage lit
 * alors ce qui est enregistré. [open] démarre sur le fournisseur recommandé.
 */
private data class Editor(
    val open: AiProvider? = OFFERED.firstOrNull(),
    val draft: ProviderForm? = null,
    val check: KeyCheck = KeyCheck.Idle,
    val validated: Boolean = false,
) {
    /** Ce qu'on a tapé, ou ce qui est rangé pour le fournisseur ouvert. */
    fun formFor(stored: AiSetup): ProviderForm = draft ?: open?.let(stored::formFor) ?: ProviderForm()
}

/** Le formulaire prérempli ; sans clé, l'URL par défaut du fournisseur. */
private fun AiSetup.formFor(provider: AiProvider): ProviderForm {
    val stored = credentials[provider]
    return ProviderForm(
        apiKey = stored?.apiKey?.value.orEmpty(),
        model = stored?.model ?: provider.suggestedModels.firstOrNull().orEmpty(),
        baseUrl = stored?.baseUrl ?: provider.defaultBaseUrl,
    )
}

/** Les trois valeurs saisies, sans la révélation. */
private fun ProviderForm.sameValuesAs(other: ProviderForm): Boolean =
    apiKey == other.apiKey && model == other.model && baseUrl == other.baseUrl

private fun ProviderForm.credentials() =
    ProviderCredentials(apiKey = ApiKey(apiKey.trim()), model = model.trim(), baseUrl = baseUrl.trim())

private fun ProviderForm.configurationFor(provider: AiProvider) = AiConfiguration(
    provider = provider,
    apiKey = ApiKey(apiKey.trim()),
    model = model.trim(),
    baseUrl = baseUrl.trim(),
)

/** Un compte du domaine, prêt à s'afficher : les appels, et les jetons additionnés. */
private fun AiUsageEntry.toRow() = UsageRow(
    provider = provider,
    model = model,
    calls = calls,
    tokens = input + output,
)
