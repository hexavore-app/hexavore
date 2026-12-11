package app.hexavore.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hexavore.core.designsystem.component.NoticeDot
import app.hexavore.core.designsystem.component.ScreenTopBar
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.notice.Notice
import app.hexavore.domain.reminder.Reminder
import java.time.LocalTime

/**
 * De quoi l'application a le droit de parler : les pastilles (vues en l'ouvrant), puis les
 * rappels (qui sonnent dehors). Chaque pastille montre si elle est allumée maintenant, ce
 * qui dit ce qu'elle surveille.
 */
@Composable
internal fun NoticeSettingsRoute(onClose: () -> Unit, viewModel: NoticeSettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    NoticeSettingsScreen(
        state = state,
        onToggle = viewModel::onToggle,
        onToggleTips = viewModel::onToggleTips,
        onToggleReminder = viewModel::onToggleReminder,
        onReminderTime = viewModel::onReminderTime,
        onClose = onClose,
    )
}

@Composable
internal fun NoticeSettingsScreen(
    state: NoticeUiState,
    onToggle: (Notice, Boolean) -> Unit,
    onToggleTips: (Boolean) -> Unit,
    onToggleReminder: (Reminder, Boolean) -> Unit,
    onReminderTime: (Reminder, LocalTime) -> Unit,
    onClose: () -> Unit,
) {
    Scaffold(
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.notices_title),
                onClose = onClose,
                closeLabel = stringResource(R.string.notices_close),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Spacing.screenMargin)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        ) {
            Text(
                text = stringResource(R.string.notices_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // L'ordre de l'enumeration.
            Notice.entries.forEach { notice ->
                NoticeRow(
                    notice = notice,
                    enabled = notice in state.enabled,
                    active = notice in state.active,
                    onToggle = { onToggle(notice, it) },
                )
            }

            // Les astuces se voient aussi en ouvrant l'application.
            TipsRow(enabled = state.tips, onToggle = onToggleTips)

            // Les rappels, apres : ils sonnent dehors.
            ReminderSection(setup = state.reminders, onToggle = onToggleReminder, onTime = onReminderTime)
        }
    }
}

@Composable
private fun NoticeRow(notice: Notice, enabled: Boolean, active: Boolean, onToggle: (Boolean) -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.cardPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = stringResource(notice.titleRes), style = MaterialTheme.typography.titleSmall)
                    if (active) {
                        NoticeDot(
                            label = stringResource(R.string.notices_active_now),
                            modifier = Modifier.padding(start = Spacing.sm),
                        )
                    }
                }
                Text(
                    text = stringResource(notice.bodyRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            NamedSwitch(
                name = stringResource(notice.titleRes),
                checked = enabled,
                onCheckedChange = onToggle,
                tag = SettingsTestTags.notice(notice),
            )
        }
    }
}

/**
 * Les astuces : le chemin du retour de « Ne plus afficher d'astuces ». Pas de point « en ce
 * moment ».
 */
@Composable
private fun TipsRow(enabled: Boolean, onToggle: (Boolean) -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.cardPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(text = stringResource(R.string.notices_tips_title), style = MaterialTheme.typography.titleSmall)
                Text(
                    text = stringResource(R.string.notices_tips_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            NamedSwitch(
                name = stringResource(R.string.notices_tips_title),
                checked = enabled,
                onCheckedChange = onToggle,
                tag = SettingsTestTags.TIPS,
            )
        }
    }
}

/** Sans `else` : une pastille sans titre ni description ne compile pas. */
private val Notice.titleRes: Int
    get() = when (this) {
        Notice.AI_NOT_CONFIGURED -> R.string.notices_ai_absent_title
        Notice.AI_KEY_REJECTED -> R.string.notices_ai_rejected_title
        Notice.WEIGHT_STALE -> R.string.notices_weight_title
        Notice.YESTERDAY_EMPTY -> R.string.notices_yesterday_title
    }

private val Notice.bodyRes: Int
    get() = when (this) {
        Notice.AI_NOT_CONFIGURED -> R.string.notices_ai_absent_body
        Notice.AI_KEY_REJECTED -> R.string.notices_ai_rejected_body
        Notice.WEIGHT_STALE -> R.string.notices_weight_body
        Notice.YESTERDAY_EMPTY -> R.string.notices_yesterday_body
    }
