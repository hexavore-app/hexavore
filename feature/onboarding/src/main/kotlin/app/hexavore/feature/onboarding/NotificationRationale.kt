package app.hexavore.feature.onboarding

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource

/**
 * Pourquoi l'application va demander de notifier, avant que la boîte d'Android ne le
 * demande sèchement. « Pas maintenant » termine l'onboarding sans poser la question : elle
 * est alors notée posée, et l'accueil ne la repose pas.
 */
@Composable
internal fun NotificationRationaleDialog(onAccept: () -> Unit, onDecline: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(OnboardingTestTags.NOTIFICATION_RATIONALE),
        title = { Text(text = stringResource(R.string.onboarding_notifications_title)) },
        text = { Text(text = stringResource(R.string.onboarding_notifications_body)) },
        confirmButton = {
            TextButton(onClick = onAccept, modifier = Modifier.testTag(OnboardingTestTags.NOTIFICATION_ACCEPT)) {
                Text(text = stringResource(R.string.onboarding_notifications_accept))
            }
        },
        dismissButton = {
            TextButton(onClick = onDecline, modifier = Modifier.testTag(OnboardingTestTags.NOTIFICATION_DECLINE)) {
                Text(text = stringResource(R.string.onboarding_notifications_decline))
            }
        },
    )
}
