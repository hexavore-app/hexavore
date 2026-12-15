package app.hexavore.feature.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.hexavore.core.designsystem.component.DraftTextField
import app.hexavore.core.designsystem.component.NeonButton
import app.hexavore.core.designsystem.component.SlowAnalysisNote
import app.hexavore.core.designsystem.component.SparkleGlyph
import app.hexavore.core.designsystem.component.aiErrorMessage
import app.hexavore.core.designsystem.theme.Spacing

/**
 * Sous une proposition pas encore enregistrée : la faire reprendre par l'IA, ou annuler la
 * dernière reprise. La question s'ouvre dans [RevisionDialog].
 */
@Composable
internal fun RevisionCard(state: EntryUiState.Content, actions: EntryActions, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            SparkleGlyph(contentDescription = "")
            Text(
                text = stringResource(
                    if (state.revisionUndoable) R.string.entry_revise_done else R.string.entry_revise_prompt,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // Le lecteur d'ecran apprend que les lignes ont change.
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (state.revisionUndoable) {
                TextButton(onClick = actions.onUndoRevision) { Text(stringResource(R.string.entry_revise_undo)) }
            }
        }
        NeonButton(
            text = stringResource(R.string.entry_revise_open),
            onClick = actions.onAskRevision,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (state.revision != RevisionPhase.Idle) {
        RevisionDialog(state.revision, actions)
    }
}

/**
 * La question « qu'est-ce qui ne va pas ? », l'attente, puis l'échec s'il y en a un. Le
 * texte tapé survit à l'échec : on réessaie sans le réécrire. Pendant l'attente, seule
 * « Arrêter » ferme la boîte, et le formulaire dessous ne bouge pas.
 */
@Composable
private fun RevisionDialog(phase: RevisionPhase, actions: EntryActions) {
    var request by rememberSaveable { mutableStateOf("") }
    val working = phase is RevisionPhase.Working

    AlertDialog(
        onDismissRequest = actions.onDismissRevision,
        properties = DialogProperties(dismissOnClickOutside = !working),
        title = { Text(stringResource(R.string.entry_revise_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                when (phase) {
                    is RevisionPhase.Working -> RevisionWaiting(phase)
                    else -> {
                        Text(
                            text = stringResource(R.string.entry_revise_hint),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        DraftTextField(
                            initial = request,
                            onValueChange = { request = it },
                            label = stringResource(R.string.entry_revise_field),
                            minLines = FIELD_LINES,
                            maxLines = FIELD_MAX_LINES,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = stringResource(R.string.entry_revise_example),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (phase is RevisionPhase.Failed) {
                    Text(
                        text = aiErrorMessage(phase.error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            if (!working) {
                TextButton(onClick = { actions.onRevise(request) }, enabled = request.isNotBlank()) {
                    val failed = phase is RevisionPhase.Failed
                    Text(stringResource(if (failed) R.string.entry_revise_retry else R.string.entry_revise_send))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissRevision) {
                Text(stringResource(if (working) R.string.entry_revise_stop else R.string.entry_revise_cancel))
            }
        },
    )
}

/** L'indicateur, la phrase, et la note des analyses lentes. */
@Composable
private fun RevisionWaiting(phase: RevisionPhase.Working) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        CircularProgressIndicator(modifier = Modifier.size(ProgressSize))
        Text(text = stringResource(R.string.entry_revise_working), style = MaterialTheme.typography.bodyMedium)
    }
    phase.slow?.let { SlowAnalysisNote(it) }
}

private const val FIELD_LINES = 3
private const val FIELD_MAX_LINES = 6

private val ProgressSize: Dp = 24.dp
