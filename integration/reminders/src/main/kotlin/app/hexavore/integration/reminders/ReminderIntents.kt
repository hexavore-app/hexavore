package app.hexavore.integration.reminders

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.hexavore.domain.reminder.Reminder

/**
 * Le lien entre une notification et l'application : elle ouvre le lanceur (ce module ne
 * connaît pas `MainActivity`) en disant quel rappel a été touché, pour que le journal le
 * sache.
 */
object ReminderIntents {
    private const val EXTRA = "app.hexavore.reminder"

    /** Le rappel touché, si l'application a été ouverte par l'un d'eux. */
    fun touched(intent: Intent?): Reminder? =
        intent?.getStringExtra(EXTRA)?.let { name -> Reminder.entries.firstOrNull { it.name == name } }

    /**
     * Un code de requête par rappel : sinon Android réutiliserait l'intention du premier,
     * avec son rappel. `FLAG_IMMUTABLE`, exigé depuis Android 12.
     */
    internal fun open(context: Context, reminder: Reminder): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        launch.putExtra(EXTRA, reminder.name)
        return PendingIntent.getActivity(
            context,
            reminder.ordinal,
            launch,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
