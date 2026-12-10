package app.hexavore.di

import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.reminder.PostedReminders
import app.hexavore.domain.reminder.ReminderScheduler
import app.hexavore.domain.reminder.ReminderSettings
import app.hexavore.domain.time.Clock
import app.hexavore.domain.usecase.ChooseReminder
import app.hexavore.domain.usecase.ObserveReminders
import app.hexavore.domain.usecase.ShouldRemind
import app.hexavore.integration.reminders.NotificationLook
import app.hexavore.integration.reminders.NotificationTray
import app.hexavore.integration.reminders.WorkManagerReminders
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import app.hexavore.core.designsystem.R as DesignSystem

/** Les rappels. Choisir replanifie, dans le cas d'usage. */
@Module
@InstallIn(SingletonComponent::class)
object ReminderModule {
    @Provides
    fun reminderScheduler(scheduler: WorkManagerReminders): ReminderScheduler = scheduler

    @Provides
    fun postedReminders(tray: NotificationTray): PostedReminders = tray

    /** L'icone et la teinte, du design system, assemblees ici. */
    @Provides
    fun notificationLook(): NotificationLook = NotificationLook(
        icon = DesignSystem.drawable.ic_notification,
        color = DesignSystem.color.neon_notification,
    )

    @Provides
    fun observeReminders(settings: ReminderSettings): ObserveReminders = ObserveReminders(settings)

    @Provides
    fun chooseReminder(settings: ReminderSettings, scheduler: ReminderScheduler): ChooseReminder =
        ChooseReminder(settings, scheduler)

    @Provides
    fun shouldRemind(diary: DiaryRepository, settings: ReminderSettings, clock: Clock): ShouldRemind =
        ShouldRemind(diary, settings, clock)
}
