package app.hexavore.integration.reminders

import android.content.Context
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderLine
import app.hexavore.domain.reminder.ReminderMessage

/** Ce que dit un rappel : sa phrase, ou l'annonce de sa pause. Sans `else`, pour que rien ne manque. */
internal object ReminderTexts {
    fun title(context: Context, message: ReminderMessage): String {
        val line = message.line ?: return context.getString(R.string.reminder_pause_title)
        if (line == ReminderLine.STREAK_TOGETHER) {
            return context.resources.getQuantityString(
                R.plurals.reminder_streak_together_title,
                message.streakDays,
                message.streakDays,
            )
        }
        return context.getString(titleOf(line))
    }

    fun body(context: Context, message: ReminderMessage): String {
        val line = message.line ?: return context.getString(pauseOf(message.reminder))
        val name = message.again?.name.orEmpty()
        val left = message.kcalLeft ?: 0
        val days = message.streakDays
        val crystal = message.kind == GrowthKind.CRYSTAL
        return when (line) {
            ReminderLine.BREAKFAST_HELLO -> context.getString(R.string.reminder_breakfast_hello_body)
            ReminderLine.BREAKFAST_SENTENCE -> context.getString(R.string.reminder_breakfast_sentence_body)
            ReminderLine.BREAKFAST_AGAIN -> context.getString(R.string.reminder_breakfast_again_body, name)
            ReminderLine.BREAKFAST_GROW -> context.getString(
                if (crystal) R.string.reminder_breakfast_grow_body_crystal else R.string.reminder_breakfast_grow_body_plant,
            )
            ReminderLine.LUNCH_SENTENCE -> context.getString(R.string.reminder_lunch_sentence_body)
            ReminderLine.LUNCH_LEFT -> context.getString(R.string.reminder_lunch_left_body, left)
            ReminderLine.LUNCH_AGAIN -> context.getString(R.string.reminder_lunch_again_body, name)
            ReminderLine.LUNCH_GROW -> context.getString(
                if (crystal) R.string.reminder_lunch_grow_body_crystal else R.string.reminder_lunch_grow_body_plant,
            )
            ReminderLine.DINNER_LAST -> context.getString(R.string.reminder_dinner_last_body)
            ReminderLine.DINNER_LEFT -> context.getString(R.string.reminder_dinner_left_body, left)
            ReminderLine.DINNER_AGAIN -> context.getString(R.string.reminder_dinner_again_body, name)
            ReminderLine.DINNER_GROW -> context.getString(
                if (crystal) R.string.reminder_dinner_grow_body_crystal else R.string.reminder_dinner_grow_body_plant,
            )
            ReminderLine.STREAK_TOGETHER -> context.getString(R.string.reminder_streak_together_body)
            ReminderLine.STREAK_NEXT ->
                context.resources.getQuantityString(R.plurals.reminder_streak_next_body, days + 1, days + 1)
            ReminderLine.STREAK_TONIGHT ->
                context.resources.getQuantityString(R.plurals.reminder_streak_tonight_body, days, days)
        }
    }

    /** Pour l'écran verrouillé : ni plat, ni chiffre. */
    fun public(context: Context, reminder: Reminder): String = context.getString(
        when (reminder) {
            Reminder.BREAKFAST -> R.string.reminder_public_breakfast
            Reminder.LUNCH -> R.string.reminder_public_lunch
            Reminder.DINNER -> R.string.reminder_public_dinner
            Reminder.STREAK -> R.string.reminder_public_streak
        },
    )

    private fun titleOf(line: ReminderLine): Int = when (line) {
        ReminderLine.BREAKFAST_HELLO -> R.string.reminder_breakfast_hello_title
        ReminderLine.BREAKFAST_SENTENCE -> R.string.reminder_breakfast_sentence_title
        ReminderLine.BREAKFAST_AGAIN -> R.string.reminder_breakfast_again_title
        ReminderLine.BREAKFAST_GROW -> R.string.reminder_breakfast_grow_title
        ReminderLine.LUNCH_SENTENCE -> R.string.reminder_lunch_sentence_title
        ReminderLine.LUNCH_LEFT -> R.string.reminder_lunch_left_title
        ReminderLine.LUNCH_AGAIN -> R.string.reminder_lunch_again_title
        ReminderLine.LUNCH_GROW -> R.string.reminder_lunch_grow_title
        ReminderLine.DINNER_LAST -> R.string.reminder_dinner_last_title
        ReminderLine.DINNER_LEFT -> R.string.reminder_dinner_left_title
        ReminderLine.DINNER_AGAIN -> R.string.reminder_dinner_again_title
        ReminderLine.DINNER_GROW -> R.string.reminder_dinner_grow_title
        // Au pluriel, lu plus haut.
        ReminderLine.STREAK_TOGETHER -> R.plurals.reminder_streak_together_title
        ReminderLine.STREAK_NEXT -> R.string.reminder_streak_next_title
        ReminderLine.STREAK_TONIGHT -> R.string.reminder_streak_tonight_title
    }

    private fun pauseOf(reminder: Reminder): Int = when (reminder) {
        Reminder.BREAKFAST -> R.string.reminder_pause_breakfast_body
        Reminder.LUNCH -> R.string.reminder_pause_lunch_body
        Reminder.DINNER -> R.string.reminder_pause_dinner_body
        Reminder.STREAK -> R.string.reminder_pause_streak_body
    }
}
