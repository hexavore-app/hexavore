package app.hexavore.integration.reminders

import android.content.Context
import app.hexavore.domain.progress.GrowthKind
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderLine
import app.hexavore.domain.reminder.ReminderMessage

/**
 * Ce que dit un rappel : sa phrase, ou l'annonce de sa pause. Les `when` sur une ligne n'ont
 * pas de `else` : une ligne ajoutée ne compile pas tant qu'elle n'a pas de texte.
 */
internal object ReminderTexts {
    fun title(context: Context, message: ReminderMessage): String = when (val line = message.line) {
        null -> context.getString(R.string.reminder_pause_title)
        ReminderLine.STREAK_TOGETHER -> context.resources.getQuantityString(
            R.plurals.reminder_streak_together_title,
            message.streakDays,
            message.streakDays,
        )
        else -> context.getString(titleOf(line))
    }

    fun body(context: Context, message: ReminderMessage): String = when (val line = message.line) {
        null -> context.getString(pauseOf(message.reminder))
        else -> bodyOf(context, line, message)
    }

    /** Pour l'écran verrouillé : ni plat, ni chiffre. */
    fun public(context: Context, reminder: Reminder): String = context.getString(
        when (reminder) {
            Reminder.BREAKFAST -> R.string.reminder_public_breakfast
            Reminder.LUNCH -> R.string.reminder_public_lunch
            Reminder.DINNER -> R.string.reminder_public_dinner
            Reminder.STREAK -> R.string.reminder_public_streak
            Reminder.WEIGHING -> R.string.reminder_public_weighing
            Reminder.RETURN -> R.string.reminder_public_return
            Reminder.STAGE, Reminder.FADING -> R.string.reminder_public_growing
            Reminder.ADJUSTMENT -> R.string.reminder_public_adjustment
        },
    )

    /** Chaque rappel a sa famille de lignes : un `when` par famille reste lisible et sous le seuil. */
    private fun titleOf(line: ReminderLine): Int = when (line.reminder) {
        Reminder.BREAKFAST, Reminder.LUNCH, Reminder.DINNER -> mealTitleOf(line)
        Reminder.STREAK -> streakTitleOf(line)
        Reminder.WEIGHING -> R.string.reminder_weighing_title
        Reminder.RETURN -> returnTitleOf(line)
        Reminder.STAGE -> R.string.reminder_stage_title
        Reminder.FADING -> R.string.reminder_fading_title
        Reminder.ADJUSTMENT -> R.string.reminder_adjustment_title
    }

    private fun mealTitleOf(line: ReminderLine): Int = when (line) {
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
        else -> error("$line n'est pas une phrase de repas")
    }

    private fun streakTitleOf(line: ReminderLine): Int = when (line) {
        ReminderLine.STREAK_NEXT -> R.string.reminder_streak_next_title
        ReminderLine.STREAK_TONIGHT -> R.string.reminder_streak_tonight_title
        else -> error("$line n'est pas une phrase de la série")
    }

    private fun bodyOf(context: Context, line: ReminderLine, message: ReminderMessage): String = when (line.reminder) {
        Reminder.BREAKFAST, Reminder.LUNCH, Reminder.DINNER -> mealBody(
            context = context,
            line = line,
            name = message.again?.name.orEmpty(),
            left = message.kcalLeft ?: 0,
            crystal = message.kind == GrowthKind.CRYSTAL,
        )
        Reminder.STREAK -> streakBody(context, line, message.streakDays)
        Reminder.WEIGHING -> context.getString(R.string.reminder_weighing_body)
        Reminder.RETURN -> returnBody(context, line)
        Reminder.STAGE -> context.getString(R.string.reminder_stage_body)
        Reminder.FADING -> context.getString(R.string.reminder_fading_body)
        Reminder.ADJUSTMENT -> context.getString(R.string.reminder_adjustment_body)
    }

    private fun mealBody(context: Context, line: ReminderLine, name: String, left: Int, crystal: Boolean): String =
        when (line) {
            ReminderLine.BREAKFAST_HELLO -> context.getString(R.string.reminder_breakfast_hello_body)
            ReminderLine.BREAKFAST_SENTENCE -> context.getString(R.string.reminder_breakfast_sentence_body)
            ReminderLine.BREAKFAST_AGAIN -> context.getString(R.string.reminder_breakfast_again_body, name)
            ReminderLine.BREAKFAST_GROW -> grow(
                context,
                crystal,
                R.string.reminder_breakfast_grow_body_crystal,
                R.string.reminder_breakfast_grow_body_plant,
            )
            ReminderLine.LUNCH_SENTENCE -> context.getString(R.string.reminder_lunch_sentence_body)
            ReminderLine.LUNCH_LEFT -> context.getString(R.string.reminder_lunch_left_body, left)
            ReminderLine.LUNCH_AGAIN -> context.getString(R.string.reminder_lunch_again_body, name)
            ReminderLine.LUNCH_GROW -> grow(
                context,
                crystal,
                R.string.reminder_lunch_grow_body_crystal,
                R.string.reminder_lunch_grow_body_plant,
            )
            ReminderLine.DINNER_LAST -> context.getString(R.string.reminder_dinner_last_body)
            ReminderLine.DINNER_LEFT -> context.getString(R.string.reminder_dinner_left_body, left)
            ReminderLine.DINNER_AGAIN -> context.getString(R.string.reminder_dinner_again_body, name)
            ReminderLine.DINNER_GROW -> grow(
                context,
                crystal,
                R.string.reminder_dinner_grow_body_crystal,
                R.string.reminder_dinner_grow_body_plant,
            )
            else -> error("$line n'est pas une phrase de repas")
        }

    private fun streakBody(context: Context, line: ReminderLine, days: Int): String = when (line) {
        ReminderLine.STREAK_TOGETHER -> context.getString(R.string.reminder_streak_together_body)
        ReminderLine.STREAK_NEXT -> context.resources.getQuantityString(
            R.plurals.reminder_streak_next_body,
            days + 1,
            days + 1,
        )
        ReminderLine.STREAK_TONIGHT -> context.resources.getQuantityString(
            R.plurals.reminder_streak_tonight_body,
            days,
            days,
        )
        else -> error("$line n'est pas une phrase de la série")
    }

    private fun pauseOf(reminder: Reminder): Int = when (reminder) {
        Reminder.BREAKFAST -> R.string.reminder_pause_breakfast_body
        Reminder.LUNCH -> R.string.reminder_pause_lunch_body
        Reminder.DINNER -> R.string.reminder_pause_dinner_body
        Reminder.STREAK -> R.string.reminder_pause_streak_body
        Reminder.WEIGHING -> R.string.reminder_pause_weighing_body
        Reminder.RETURN -> R.string.reminder_pause_return_body
        Reminder.STAGE -> R.string.reminder_pause_stage_body
        Reminder.FADING -> R.string.reminder_pause_fading_body
        Reminder.ADJUSTMENT -> R.string.reminder_pause_adjustment_body
    }
}

/** L'arbre ou le cristal, selon ce qui pousse. */
private fun grow(context: Context, crystal: Boolean, crystalText: Int, plantText: Int): String =
    context.getString(if (crystal) crystalText else plantText)

private fun returnTitleOf(line: ReminderLine): Int = when (line) {
    ReminderLine.RETURN_THREE -> R.string.reminder_return_three_title
    ReminderLine.RETURN_WEEK -> R.string.reminder_return_week_title
    else -> error("$line n'est pas une phrase de retour")
}

private fun returnBody(context: Context, line: ReminderLine): String = when (line) {
    ReminderLine.RETURN_THREE -> context.getString(R.string.reminder_return_three_body)
    ReminderLine.RETURN_WEEK -> context.getString(R.string.reminder_return_week_body)
    else -> error("$line n'est pas une phrase de retour")
}
