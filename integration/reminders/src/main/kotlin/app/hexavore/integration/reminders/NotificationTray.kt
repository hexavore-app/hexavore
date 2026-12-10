package app.hexavore.integration.reminders

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import app.hexavore.domain.reminder.PostedReminders
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Efface les rappels affichés : ouvrir l'application les rend tous caducs (le rappel de 8 h
 * restait affiché pendant qu'on notait son petit-déjeuner).
 */
@Singleton
class NotificationTray @Inject constructor(@ApplicationContext private val context: Context) : PostedReminders {
    override fun clear() {
        // Aucune permission pour retirer ce qu'on a pose.
        runCatching { NotificationManagerCompat.from(context).cancelAll() }
    }
}
