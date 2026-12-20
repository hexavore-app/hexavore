package app.hexavore.feature.settings

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.hexavore.core.designsystem.theme.Spacing
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderPlan
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Les rappels, leurs interrupteurs et leurs heures, sous les pastilles. L'heure se règle :
 * 12 h 30 n'est qu'un défaut, et une heure apprise des repas le dit.
 */
@Composable
internal fun ReminderSection(
    plan: ReminderPlan,
    onToggle: (Reminder, Boolean) -> Unit,
    onTime: (Reminder, LocalTime) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards)) {
        Text(text = stringResource(R.string.reminders_title), style = MaterialTheme.typography.titleMedium)
        Text(
            text = stringResource(R.string.reminders_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        PermissionNotice(anyEnabled = plan.setup.enabled.isNotEmpty())

        // L'ordre de l'enumeration.
        Reminder.entries.forEach { reminder ->
            ReminderRow(
                reminder = reminder,
                enabled = reminder in plan.setup,
                time = plan[reminder],
                learned = plan.isLearned(reminder),
                onToggle = { onToggle(reminder, it) },
                onTime = { onTime(reminder, it) },
            )
        }
    }
}

/**
 * Ce qu'on dit quand le système bloque les notifications, rien sinon. La permission se
 * demande ici, au moment où elle a un sens. Le bouton mène toujours quelque part (la boîte,
 * ou l'écran d'Android), et l'avertissement se relit au retour.
 */
@Composable
private fun PermissionNotice(anyEnabled: Boolean) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(context.notificationsAllowed()) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = context.notificationsAllowed()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = context.notificationsAllowed() }

    if (granted || !anyEnabled) return

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(text = stringResource(R.string.reminders_blocked), style = MaterialTheme.typography.bodyMedium)
            TextButton(
                onClick = {
                    if (context.mayAskNotifications()) {
                        request.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        context.openNotificationSettings()
                    }
                },
            ) {
                Text(stringResource(R.string.reminders_allow))
            }
        }
    }
}

/** Un rappel : son nom, ce qu'il dit, son heure, et son interrupteur. */
@Composable
private fun ReminderRow(
    reminder: Reminder,
    enabled: Boolean,
    time: LocalTime,
    learned: Boolean,
    onToggle: (Boolean) -> Unit,
    onTime: (LocalTime) -> Unit,
) {
    val context = LocalContext.current

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(Spacing.cardPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(text = stringResource(reminder.titleRes), style = MaterialTheme.typography.titleSmall)
                Text(
                    text = stringResource(reminder.bodyRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Grise quand le rappel est eteint, mais toujours tapable.
                TextButton(
                    onClick = { context.pickTime(time, onTime) },
                    modifier = Modifier.testTag(SettingsTestTags.reminderTime(reminder)),
                ) {
                    Text(text = time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)))
                }
                if (learned) {
                    Text(
                        text = stringResource(R.string.reminders_learned),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            NamedSwitch(
                name = stringResource(reminder.titleRes),
                checked = enabled,
                onCheckedChange = onToggle,
                tag = SettingsTestTags.reminder(reminder),
            )
        }
    }
}

/**
 * Le sélecteur d'heure du système (12 ou 24 heures selon l'appareil), jamais un champ à
 * taper.
 */
private fun Context.pickTime(current: LocalTime, onPicked: (LocalTime) -> Unit) {
    TimePickerDialog(
        this,
        { _, hour, minute -> onPicked(LocalTime.of(hour, minute)) },
        current.hour,
        current.minute,
        android.text.format.DateFormat.is24HourFormat(this),
    ).show()
}

/** Sans `else` : un rappel sans libellés ne compile pas. */
private val Reminder.titleRes: Int
    get() = when (this) {
        Reminder.BREAKFAST -> R.string.reminders_breakfast_title
        Reminder.LUNCH -> R.string.reminders_lunch_title
        Reminder.DINNER -> R.string.reminders_dinner_title
        Reminder.STREAK -> R.string.reminders_streak_title
        Reminder.WEIGHING -> R.string.reminders_weighing_title
        Reminder.STAGE -> R.string.reminders_stage_title
        Reminder.FADING -> R.string.reminders_fading_title
        Reminder.ADJUSTMENT -> R.string.reminders_adjustment_title
        Reminder.RETURN -> R.string.reminders_return_title
    }

private val Reminder.bodyRes: Int
    get() = when (this) {
        Reminder.BREAKFAST -> R.string.reminders_meal_body
        Reminder.LUNCH -> R.string.reminders_meal_body
        Reminder.DINNER -> R.string.reminders_meal_body
        Reminder.STREAK -> R.string.reminders_streak_body
        Reminder.WEIGHING -> R.string.reminders_weighing_body
        Reminder.RETURN -> R.string.reminders_return_body
        Reminder.STAGE -> R.string.reminders_stage_body
        Reminder.FADING -> R.string.reminders_fading_body
        Reminder.ADJUSTMENT -> R.string.reminders_adjustment_body
    }
