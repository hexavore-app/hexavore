package app.hexavore.core.designsystem.component

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.hexavore.core.designsystem.R

/**
 * La caméra est refusée pour de bon : Android ne redemande plus, et l'écran ouvre les
 * réglages d'Hexavore. La phrase cite aussi la galerie, qui marche sans permission. Partagé
 * par l'analyse et la validation.
 */
@Composable
fun CameraRefusedDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.ds_camera_refused_title)) },
        text = { Text(text = stringResource(R.string.ds_camera_refused_body)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    // Sans ecran de reglages par application, la boite se referme.
                    runCatching { context.openAppSettings() }
                },
            ) { Text(text = stringResource(R.string.ds_camera_refused_settings)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.ds_camera_refused_close)) }
        },
    )
}

/** Les réglages d'Hexavore dans Android : le seul chemin vers une permission refusée pour de bon. */
private fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
