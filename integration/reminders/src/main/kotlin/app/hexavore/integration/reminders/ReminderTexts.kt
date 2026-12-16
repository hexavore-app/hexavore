package app.hexavore.integration.reminders

import androidx.annotation.StringRes
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.Ring

/** Ce que dit un rappel : le sien, ou l'annonce de sa pause. Sans `else`, pour que rien ne manque. */
internal object ReminderTexts {
    @StringRes
    fun title(reminder: Reminder, ring: Ring): Int = if (ring == Ring.PAUSE) {
        R.string.reminder_pause_title
    } else {
        when (reminder) {
            Reminder.BREAKFAST -> R.string.reminder_breakfast_title
            Reminder.LUNCH -> R.string.reminder_lunch_title
            Reminder.DINNER -> R.string.reminder_dinner_title
            Reminder.STREAK -> R.string.reminder_streak_title
        }
    }

    @StringRes
    fun body(reminder: Reminder, ring: Ring): Int = if (ring == Ring.PAUSE) {
        when (reminder) {
            Reminder.BREAKFAST -> R.string.reminder_pause_breakfast_body
            Reminder.LUNCH -> R.string.reminder_pause_lunch_body
            Reminder.DINNER -> R.string.reminder_pause_dinner_body
            Reminder.STREAK -> R.string.reminder_pause_streak_body
        }
    } else {
        when (reminder) {
            Reminder.BREAKFAST -> R.string.reminder_breakfast_body
            Reminder.LUNCH -> R.string.reminder_lunch_body
            Reminder.DINNER -> R.string.reminder_dinner_body
            Reminder.STREAK -> R.string.reminder_streak_body
        }
    }
}
