package app.hexavore.feature.settings

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat

/**
 * Les notifications sonneront-elles ? Ce que dit le système et pas la seule permission :
 * avant Android 13, on les éteint sans permission.
 */
internal fun Context.notificationsAllowed(): Boolean = NotificationManagerCompat.from(this).areNotificationsEnabled()

/**
 * Android rouvrira-t-il sa boîte ? Refusée deux fois, elle ne s'ouvre plus. La question a
 * toujours été posée avant : un refus renvoie aux réglages d'Android.
 */
internal fun Context.mayAskNotifications(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
    findActivity()?.let(::willAskAgain) == true

private fun willAskAgain(activity: Activity): Boolean =
    ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)

/**
 * L'écran des notifications d'Hexavore dans Android. S'il n'existe pas, l'appui ne fait
 * rien.
 */
internal fun Context.openNotificationSettings() {
    runCatching {
        startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
