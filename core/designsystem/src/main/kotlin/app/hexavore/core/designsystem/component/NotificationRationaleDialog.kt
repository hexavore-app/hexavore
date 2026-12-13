package app.hexavore.core.designsystem.component

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.R

/**
 * Pourquoi l'application va demander de notifier, avant que la boîte d'Android ne le
 * demande sèchement. À la fin de l'onboarding, ou à l'accueil pour qui ne l'a pas vu (un
 * nouveau téléphone restauré). « Pas maintenant » ne pose pas la question : elle est alors
 * notée posée, et ne revient pas.
 */
@Composable
fun NotificationRationaleDialog(onAccept: () -> Unit, onDecline: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(NotificationRationaleTags.DIALOG),
        title = { Text(text = stringResource(R.string.ds_notifications_title)) },
        text = { Text(text = stringResource(R.string.ds_notifications_body)) },
        confirmButton = {
            TextButton(onClick = onAccept, modifier = Modifier.testTag(NotificationRationaleTags.ACCEPT)) {
                Text(text = stringResource(R.string.ds_notifications_accept))
            }
        },
        dismissButton = {
            TextButton(onClick = onDecline, modifier = Modifier.testTag(NotificationRationaleTags.DECLINE)) {
                Text(text = stringResource(R.string.ds_notifications_decline))
            }
        },
    )
}

/** Les étiquettes de test de [NotificationRationaleDialog]. */
object NotificationRationaleTags {
    const val DIALOG = "notification_rationale"
    const val ACCEPT = "notification_rationale_accept"
    const val DECLINE = "notification_rationale_decline"
}
