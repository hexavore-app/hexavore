package app.hexavore.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.ScreenTopBar
import app.hexavore.core.designsystem.theme.Spacing
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * La sauvegarde locale : emporter ses données, les remettre, ou tout effacer. Effacer est
 * en dessous, sous un bouton de contour et un mot à écrire, juste sous l'export.
 */
@Composable
internal fun BackupRoute(
    onClose: () -> Unit,
    /** Appelé après une restauration réussie, si l'écran doit alors céder la place. */
    onRestored: (() -> Unit)? = null,
    viewModel: BackupViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.message) {
        if (onRestored != null && state.message is BackupMessage.Restored) onRestored()
    }

    // La capture precede le choix du document : on ecrit l'etat de la demande.
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME)) { uri ->
        uri?.let { chosen -> viewModel.onExport { writeDocument(context, chosen) } }
    }
    val openDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        viewModel.onImport { uri?.let { chosen -> readDocument(context, chosen) } }
    }

    BackupScreen(
        state = state,
        onExport = { createDocument.launch(viewModel.proposedName()) },
        onImport = { openDocument.launch(arrayOf(BACKUP_MIME, LEGACY_MIME, ANY_MIME)) },
        onUndo = viewModel::onUndoRestore,
        onErase = viewModel::onErase,
        onMessageShown = viewModel::onMessageShown,
        onClose = onClose,
    )
}

@Composable
internal fun BackupScreen(
    state: BackupUiState,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onUndo: () -> Unit,
    onErase: () -> Unit,
    onMessageShown: () -> Unit,
    onClose: () -> Unit,
) {
    // Une seule boite a la fois.
    var asking by rememberSaveable { mutableStateOf<BackupAsk?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val message = state.message?.let { wording(it) }

    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        snackbar.showSnackbar(message)
        onMessageShown()
    }

    Scaffold(
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.backup_title),
                onClose = onClose,
                closeLabel = stringResource(R.string.backup_close),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Spacing.screenMargin)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        ) {
            BackupCards(
                enabled = !state.busy,
                undoSince = state.undoSince,
                onExport = onExport,
                onAsk = { asking = it },
            )
        }
    }

    asking?.let { ask ->
        BackupConfirmation(
            ask = ask,
            onConfirm = {
                asking = null
                when (ask) {
                    BackupAsk.RESTORE -> onImport()
                    BackupAsk.UNDO -> onUndo()
                    BackupAsk.ERASE -> onErase()
                }
            },
            onDismiss = { asking = null },
        )
    }
}

/**
 * Les gestes dans l'ordre : emporter, remettre, revenir en arrière (seulement après une
 * restauration), effacer.
 */
@Composable
private fun BackupCards(
    enabled: Boolean,
    undoSince: LocalDateTime?,
    onExport: () -> Unit,
    onAsk: (BackupAsk) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val moment = remember(locale) {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.LONG, FormatStyle.SHORT).withLocale(locale)
    }

    ActionCard(
        title = stringResource(R.string.backup_export_title),
        body = stringResource(R.string.backup_export_body),
        action = stringResource(R.string.backup_export_action),
        enabled = enabled,
        onClick = onExport,
        tag = SettingsTestTags.EXPORT,
    )
    ActionCard(
        title = stringResource(R.string.backup_import_title),
        body = stringResource(R.string.backup_import_body),
        action = stringResource(R.string.backup_import_action),
        enabled = enabled,
        onClick = { onAsk(BackupAsk.RESTORE) },
        tag = SettingsTestTags.IMPORT,
    )
    undoSince?.let { since ->
        ActionCard(
            title = stringResource(R.string.backup_undo_title),
            body = stringResource(R.string.backup_undo_body, moment.format(since)),
            action = stringResource(R.string.backup_undo_action),
            enabled = enabled,
            onClick = { onAsk(BackupAsk.UNDO) },
            tag = SettingsTestTags.UNDO,
        )
    }
    EraseCard(enabled = enabled, onClick = { onAsk(BackupAsk.ERASE) })
}

/** Les trois boîtes qui gardent les gestes qui remplacent ou détruisent : une à la fois. */
internal enum class BackupAsk { RESTORE, UNDO, ERASE }

/** La boîte qui garde le geste demandé. */
@Composable
private fun BackupConfirmation(ask: BackupAsk, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    when (ask) {
        BackupAsk.RESTORE -> RestoreWarningDialog(onConfirm = onConfirm, onDismiss = onDismiss)
        BackupAsk.UNDO -> UndoWarningDialog(onConfirm = onConfirm, onDismiss = onDismiss)
        BackupAsk.ERASE -> EraseConfirmDialog(onConfirm = onConfirm, onDismiss = onDismiss)
    }
}

/** Un titre, ce que le geste fait, et le bouton qui le fait. */
@Composable
private fun ActionCard(
    title: String,
    body: String,
    action: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onClick, enabled = enabled, modifier = Modifier.testTag(tag)) { Text(action) }
        }
    }
}

/** Le geste destructeur, en contour aux couleurs d'erreur : une forme différente. */
@Composable
private fun EraseCard(enabled: Boolean, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.backup_erase_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
            )
            Text(
                text = stringResource(R.string.backup_erase_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.testTag(SettingsTestTags.ERASE)) {
                Text(
                    text = stringResource(R.string.backup_erase_action),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

/** La phrase de chaque issue, choisie par l'écran. */
@Composable
private fun wording(message: BackupMessage): String = when (message) {
    is BackupMessage.Exported -> exportedText(message.sizeBytes)
    BackupMessage.ExportFailed -> stringResource(R.string.backup_export_failed)
    is BackupMessage.Restored -> pluralStringResource(R.plurals.backup_restored, message.entryCount, message.entryCount)
    is BackupMessage.Undone -> pluralStringResource(R.plurals.backup_undone, message.entryCount, message.entryCount)
    is BackupMessage.TooRecent -> stringResource(R.string.backup_too_recent, message.formatVersion)
    BackupMessage.Unreadable -> stringResource(R.string.backup_unreadable)
    BackupMessage.RestoreFailed -> stringResource(R.string.backup_restore_failed)
    BackupMessage.Erased -> stringResource(R.string.backup_erased)
}

/** Une archive zip. */
private const val BACKUP_MIME = "application/zip"

/** L'ancien format, gzip nu, encore accepté. */
private const val LEGACY_MIME = "application/gzip"

/** Beaucoup de fournisseurs annoncent `application/octet-stream` pour tout. */
private const val ANY_MIME = "application/octet-stream"

/** La taille, en Ko ou en Mo. */
@Composable
private fun exportedText(bytes: Long): String = when {
    bytes < BYTES_PER_MIB -> stringResource(R.string.backup_exported, bytes / BYTES_PER_KIB)
    else -> stringResource(R.string.backup_exported_large, bytes / BYTES_PER_MIB.toFloat())
}

private const val BYTES_PER_KIB = 1024

private const val BYTES_PER_MIB = 1024 * 1024
