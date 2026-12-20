package app.hexavore.di

import app.hexavore.core.designsystem.component.growthDrawable
import app.hexavore.domain.ai.AiCredentials
import app.hexavore.domain.diary.DiaryRepository
import app.hexavore.domain.profile.WeightLog
import app.hexavore.domain.reminder.PostedReminders
import app.hexavore.domain.reminder.ReminderAnnouncements
import app.hexavore.domain.reminder.ReminderJournal
import app.hexavore.domain.reminder.ReminderScheduler
import app.hexavore.domain.reminder.ReminderSettings
import app.hexavore.domain.time.Clock
import app.hexavore.domain.usecase.ChooseReminder
import app.hexavore.domain.usecase.ComposeReminder
import app.hexavore.domain.usecase.GetDaySummary
import app.hexavore.domain.usecase.ObserveGrowthKind
import app.hexavore.domain.usecase.ObserveProgress
import app.hexavore.domain.usecase.ObserveReminders
import app.hexavore.domain.usecase.PlanReminders
import app.hexavore.domain.usecase.ProgressReminders
import app.hexavore.domain.usecase.RescheduleReminders
import app.hexavore.domain.usecase.ShouldRemind
import app.hexavore.domain.usecase.SuggestGoalAdjustment
import app.hexavore.integration.reminders.NotificationLook
import app.hexavore.integration.reminders.NotificationTray
import app.hexavore.integration.reminders.WorkManagerReminders
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import app.hexavore.core.designsystem.R as DesignSystem

/** Les rappels. Choisir replanifie, dans le cas d'usage ; les heures en vigueur viennent du plan. */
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
        stageArt = ::growthDrawable,
    )

    @Provides
    fun planReminders(settings: ReminderSettings, diary: DiaryRepository, clock: Clock): PlanReminders =
        PlanReminders(settings, diary, clock)

    @Provides
    fun rescheduleReminders(plans: PlanReminders, scheduler: ReminderScheduler): RescheduleReminders =
        RescheduleReminders(plans, scheduler)

    @Provides
    fun observeReminders(plans: PlanReminders): ObserveReminders = ObserveReminders(plans)

    @Provides
    fun chooseReminder(settings: ReminderSettings, reschedule: RescheduleReminders): ChooseReminder =
        ChooseReminder(settings, reschedule)

    @Provides
    fun composeReminder(
        summaries: GetDaySummary,
        diary: DiaryRepository,
        credentials: AiCredentials,
        growth: ObserveGrowthKind,
        journal: ReminderJournal,
        clock: Clock,
        progress: ObserveProgress,
    ): ComposeReminder = ComposeReminder(summaries, diary, credentials, growth, journal, clock, progress)

    @Provides
    fun shouldRemind(
        diary: DiaryRepository,
        weights: WeightLog,
        plans: PlanReminders,
        journal: ReminderJournal,
        clock: Clock,
        progress: ProgressReminders,
    ): ShouldRemind = ShouldRemind(diary, weights, plans, journal, clock, progress)

    @Provides
    fun progressReminders(
        progress: ObserveProgress,
        suggestions: SuggestGoalAdjustment,
        diary: DiaryRepository,
        announcements: ReminderAnnouncements,
        clock: Clock,
    ): ProgressReminders = ProgressReminders(progress, suggestions, diary, announcements, clock)
}
