package app.hexavore.integration.reminders

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import app.hexavore.domain.diary.DishId
import app.hexavore.domain.reminder.Reminder

/** Ce qu'un toucher sur un rappel demande à l'application. */
enum class ReminderAction {
    /** La notification elle-même : ouvrir, sans plus. */
    OPEN,

    /** L'accueil, la barre de saisie prête. */
    NOTE,

    /** L'appareil photo, pour l'analyse. */
    PHOTO,

    /** La validation préremplie du plat d'hier. */
    AGAIN,
}

/** Un rappel touché : lequel, par quel bouton, et le plat d'hier pour « Comme hier ». */
data class ReminderTap(val reminder: Reminder, val action: ReminderAction, val dish: DishId? = null)

/**
 * Le lien entre une notification et l'application : elle ouvre le lanceur (ce module ne
 * connaît pas `MainActivity`) en disant quel rappel a été touché, et par quel bouton.
 */
object ReminderIntents {
    private const val REMINDER = "app.hexavore.reminder"
    private const val ACTION = "app.hexavore.reminder.action"
    private const val DISH = "app.hexavore.reminder.dish"

    /** Le rappel touché, si l'application a été ouverte par l'un d'eux. */
    fun touched(intent: Intent?): ReminderTap? {
        val reminder =
            intent?.getStringExtra(REMINDER)?.let { name -> Reminder.entries.firstOrNull { it.name == name } }
                ?: return null
        val action =
            ReminderAction.entries.firstOrNull { it.name == intent.getStringExtra(ACTION) } ?: ReminderAction.OPEN
        return ReminderTap(reminder, action, intent.getStringExtra(DISH)?.let(::DishId))
    }

    /** Un bouton ne referme pas sa notification tout seul, contrairement au toucher. */
    fun dismiss(context: Context, reminder: Reminder) {
        runCatching { NotificationManagerCompat.from(context).cancel(reminder.notificationId) }
    }

    /**
     * Un code de requête par rappel et par bouton : sinon Android réutiliserait l'intention
     * d'un autre, avec ses extras. `FLAG_IMMUTABLE`, exigé depuis Android 12.
     */
    internal fun open(context: Context, tap: ReminderTap): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        launch.putExtra(REMINDER, tap.reminder.name)
            .putExtra(ACTION, tap.action.name)
            .putExtra(DISH, tap.dish?.value)
        return PendingIntent.getActivity(
            context,
            tap.reminder.ordinal * ReminderAction.entries.size + tap.action.ordinal,
            launch,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}

/** Un rappel n'a jamais qu'une notification affichée : le suivant remplace le précédent. */
internal val Reminder.notificationId: Int get() = ordinal
