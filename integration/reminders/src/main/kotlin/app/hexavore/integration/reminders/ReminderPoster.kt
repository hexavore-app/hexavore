package app.hexavore.integration.reminders

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.hexavore.domain.reminder.Reminder
import app.hexavore.domain.reminder.ReminderJournal
import app.hexavore.domain.reminder.ReminderMessage
import app.hexavore.domain.time.Clock
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Pose un rappel qui a sonné : la notification, puis sa trace au [ReminderJournal] si elle est
 * partie. Sans permission, rien ne part et rien ne s'écrit.
 */
internal class ReminderPoster @Inject constructor(
    @ApplicationContext private val context: Context,
    private val look: NotificationLook,
    private val journal: ReminderJournal,
    private val clock: Clock,
) {
    suspend fun post(message: ReminderMessage) {
        if (notify(message)) journal.posted(message.reminder, clock.now(), message.line)
    }

    /** `true` si la notification est partie. */
    private fun notify(message: ReminderMessage): Boolean {
        if (!allowed()) return false

        ReminderChannels.ensure(context)
        val reminder = message.reminder
        val body = ReminderTexts.body(context, message)
        val builder = NotificationCompat.Builder(context, ReminderChannels.of(reminder))
            .styled()
            .setContentTitle(ReminderTexts.title(context, message))
            .setContentText(body)
            // Deplie, le texte reste entier.
            .setStyle(styleOf(message, body))
            // Elle ouvre l'application, en disant quel rappel a ete touche.
            .setContentIntent(ReminderIntents.open(context, ReminderTap(reminder, ReminderAction.OPEN)))
        actions(message).forEach { (label, tap) ->
            builder.addAction(0, context.getString(label), ReminderIntents.open(context, tap))
        }

        // Une annonce de pause ne dit rien de personnel ; un rappel, si.
        if (message.line != null) {
            builder.setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(
                    NotificationCompat.Builder(context, ReminderChannels.of(reminder))
                        .styled()
                        .setContentTitle(ReminderTexts.public(context, reminder))
                        .build(),
                )
        }

        // Reverifiee ici : Lint ne suit pas l'appel indirect, et une permission retiree
        // entre-temps leve une `SecurityException`.
        return runCatching {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (granted) NotificationManagerCompat.from(context).notify(reminder.notificationId, builder.build())
            granted
        }.getOrDefault(false)
    }

    /**
     * L'étape atteinte montre son dessin, déplié ou non. Une pause n'en montre aucun : elle ne dit
     * pas à quelle étape on en est.
     */
    private fun styleOf(message: ReminderMessage, body: String): NotificationCompat.Style {
        val picture = if (message.reminder == Reminder.STAGE && message.line != null) stagePicture(message) else null
        return if (picture != null) {
            NotificationCompat.BigPictureStyle().bigPicture(picture).setSummaryText(body)
        } else {
            NotificationCompat.BigTextStyle().bigText(body)
        }
    }

    private fun stagePicture(message: ReminderMessage): Bitmap? =
        BitmapFactory.decodeResource(context.resources, look.stageArt(message.kind, message.stage))

    /** Ce qui ne change pas d'un rappel à l'autre : l'icône, sa teinte, la catégorie. */
    private fun NotificationCompat.Builder.styled(): NotificationCompat.Builder = setSmallIcon(look.icon)
        .setColor(ContextCompat.getColor(context, look.color))
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        // Disparait au toucher.
        .setAutoCancel(true)

    /** La permission, seulement à partir d'Android 13. */
    private fun allowed(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
}

/**
 * Les boutons : « Noter » toujours, « Photo » avec une clé d'IA, « Comme hier » s'il y a un
 * plat d'hier. Rien sur une pause.
 */
private fun actions(message: ReminderMessage): List<Pair<Int, ReminderTap>> {
    if (message.line == null) return emptyList()
    val reminder = message.reminder
    return buildList {
        add(R.string.reminder_action_note to ReminderTap(reminder, ReminderAction.NOTE))
        if (message.photo) add(R.string.reminder_action_photo to ReminderTap(reminder, ReminderAction.PHOTO))
        message.again?.let { add(R.string.reminder_action_again to ReminderTap(reminder, ReminderAction.AGAIN, it.id)) }
    }
}
