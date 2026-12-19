package app.hexavore.feature.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.AnalysisVeil
import app.hexavore.core.designsystem.component.CameraRefusedDialog
import app.hexavore.core.designsystem.component.DraftTextField
import app.hexavore.core.designsystem.component.NeonButton
import app.hexavore.core.designsystem.component.NeonButtonAvailability
import app.hexavore.core.designsystem.component.NeonButtonStyle
import app.hexavore.core.designsystem.component.ScreenTopBar
import app.hexavore.core.designsystem.component.SlowAnalysisNote
import app.hexavore.core.designsystem.component.aiErrorMessage
import app.hexavore.core.designsystem.component.diagnostic
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.core.media.MealCapture
import app.hexavore.core.media.rememberMealCapture

/** L'écran d'IA, branché sur le graphe d'injection. */
@Composable
internal fun AnalyseRoute(
    onProposal: () -> Unit,
    onManual: () -> Unit,
    onClose: () -> Unit,
    shoot: Boolean = false,
    viewModel: AnalyseViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var cameraRefused by rememberSaveable { mutableStateOf(false) }
    val capture = rememberMealCapture(onJpeg = viewModel::onPhoto, onCameraRefused = { cameraRefused = true })
    if (cameraRefused) CameraRefusedDialog(onDismiss = { cameraRefused = false })

    ShootOnArrival(shoot, capture)

    // La proposition est deposee : on part. `onNavigated` referme le drapeau, sinon un
    // retour repartirait vers un depot vide.
    LaunchedEffect(state.analysed) {
        if (state.analysed) {
            viewModel.onNavigated()
            onProposal()
        }
    }

    AnalyseScreen(
        state = state,
        capture = capture,
        actions = AnalyseActions(
            onRemovePhoto = viewModel::onRemovePhoto,
            onText = viewModel::onText,
            onAnalyse = viewModel::onAnalyse,
            onCancel = viewModel::onCancel,
            onConsent = viewModel::onConsent,
            onConsentDeclined = viewModel::onConsentDeclined,
            onManual = onManual,
            onClose = onClose,
        ),
    )
}

/**
 * Ouvre l'appareil photo une fois par arrivée. Le drapeau survit à la rotation, qui
 * reconstruit l'écran sans nouvelle arrivée. Une photo annulée laisse le cadre vide,
 * utilisable.
 */
@Composable
private fun ShootOnArrival(shoot: Boolean, capture: MealCapture) {
    var shot by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(shoot) {
        if (!shoot || shot) return@LaunchedEffect
        shot = true
        capture.shoot()
    }
}

/**
 * Un cadre pour l'image, un pour le texte, un bouton en bas. Le libellé du texte change
 * selon qu'il y a une photo (il la précise) ou non (il décrit le repas).
 */
@Composable
internal fun AnalyseScreen(state: AnalyseUiState, capture: MealCapture, actions: AnalyseActions) {
    val keyboard = LocalSoftwareKeyboardController.current

    if (state.consentNeeded) {
        ConsentDialog(provider = state.provider, onAccept = actions.onConsent, onDecline = actions.onConsentDeclined)
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                ScreenTopBar(
                    title = stringResource(R.string.analyse_title),
                    onClose = actions.onClose,
                    closeLabel = stringResource(R.string.analyse_close),
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(Spacing.screenMargin)
                    // Defilement : le clavier pousserait le bouton dehors.
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                PhotoFrame(
                    photo = state.photo,
                    capture = capture,
                    onRemove = actions.onRemovePhoto,
                    modifier = Modifier.height(FrameHeight),
                )

                DraftTextField(
                    initial = state.text,
                    onValueChange = actions.onText,
                    label = stringResource(
                        if (state.photo == null) R.string.analyse_describe_label else R.string.analyse_note_label,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag(AnalyseTestTags.TEXT),
                    minLines = TEXT_LINES,
                    maxLines = TEXT_LINES,
                    // La touche du clavier ferme le clavier, au lieu d'un retour a la ligne qui
                    // y laissait coince.
                    imeAction = ImeAction.Done,
                    onImeAction = { keyboard?.hide() },
                )
                Text(
                    text = stringResource(
                        if (state.photo == null) R.string.analyse_describe_example else R.string.analyse_note_example,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Analysis(state, actions.onAnalyse)
                Failure(state, actions.onManual)
            }
        }
        if (state.analysing) AnalysisWaiting(state, actions.onCancel)
    }
}

/** L'attente d'une analyse, sur tout l'ecran : la phrase et l'annulation, sous l'hexagone. */
@Composable
private fun AnalysisWaiting(state: AnalyseUiState, onCancel: () -> Unit) {
    AnalysisVeil(modifier = Modifier.testTag(AnalyseTestTags.RUNNING)) {
        // Le meme emplacement pour les trois phrases d'attente.
        Text(
            text = stringResource(
                when {
                    state.estimating -> R.string.analyse_running_estimating
                    state.retrying -> R.string.analyse_running_busy
                    else -> R.string.analyse_running
                },
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
        TextButton(onClick = onCancel, modifier = Modifier.testTag(AnalyseTestTags.CANCEL)) {
            Text(stringResource(R.string.analyse_cancel))
        }
        // Sous l'indicateur : elle dit que l'attente est normale.
        state.slow?.let { SlowAnalysisNote(it) }
    }
}

/** Le bouton d'analyse et l'annulation, qui coupe vraiment la requête (elle se paierait). */
@Composable
private fun Analysis(state: AnalyseUiState, onAnalyse: () -> Unit) {
    // Pendant l'analyse, l'attente a son voile (AnalysisWaiting) : rien a montrer ici.
    if (state.analysing) return

    NeonButton(
        text = stringResource(R.string.analyse_submit),
        onClick = onAnalyse,
        modifier = Modifier.fillMaxWidth().testTag(AnalyseTestTags.SUBMIT),
        style = NeonButtonStyle.FILLED,
        availability = if (state.analysable) NeonButtonAvailability.AVAILABLE else NeonButtonAvailability.DISABLED,
    )
}

/** L'échec : la saisie reste, et la saisie manuelle est offerte. */
@Composable
private fun Failure(state: AnalyseUiState, onManual: () -> Unit) {
    val error = state.error ?: return

    Text(
        text = aiErrorMessage(error),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.testTag(AnalyseTestTags.FAILURE),
    )
    error.diagnostic?.let {
        Text(
            text = it,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    TextButton(onClick = onManual, modifier = Modifier.testTag(AnalyseTestTags.MANUAL)) {
        Text(stringResource(R.string.analyse_manual))
    }
}

/**
 * L'avertissement montré une fois avant la première photo envoyée, qui nomme le
 * fournisseur. Jamais pour une phrase. Refuser garde la photo.
 */
@Composable
private fun ConsentDialog(provider: String, onAccept: () -> Unit, onDecline: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDecline,
        title = { Text(stringResource(R.string.analyse_consent_title)) },
        text = {
            Text(
                if (provider.isBlank()) {
                    stringResource(R.string.analyse_consent_unnamed)
                } else {
                    stringResource(R.string.analyse_consent, provider)
                },
            )
        },
        confirmButton = {
            TextButton(onClick = onAccept, modifier = Modifier.testTag(AnalyseTestTags.CONSENT_ACCEPT)) {
                Text(stringResource(R.string.analyse_consent_accept))
            }
        },
        dismissButton = {
            TextButton(onClick = onDecline, modifier = Modifier.testTag(AnalyseTestTags.CONSENT_DECLINE)) {
                Text(stringResource(R.string.analyse_consent_decline))
            }
        },
    )
}

/** Les gestes de l'écran, rassemblés. */
@Immutable
internal data class AnalyseActions(
    val onRemovePhoto: () -> Unit,
    val onText: (String) -> Unit,
    val onAnalyse: () -> Unit,
    val onCancel: () -> Unit,
    val onConsent: () -> Unit,
    val onConsentDeclined: () -> Unit,
    val onManual: () -> Unit,
    val onClose: () -> Unit,
)

/** Une hauteur fixe : la page ne saute pas selon le texte ou l'orientation de la photo. */
private val FrameHeight = 260.dp

/** Assez pour une phrase de repas, pas assez pour cacher le bouton sous le clavier. */
private const val TEXT_LINES = 3
