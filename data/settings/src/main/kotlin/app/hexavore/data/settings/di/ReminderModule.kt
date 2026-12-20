package app.hexavore.data.settings.di

import android.content.SharedPreferences
import app.hexavore.data.settings.StoredReminderAnnouncements
import app.hexavore.data.settings.StoredReminderJournal
import app.hexavore.data.settings.StoredReminderSettings
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.reminder.ReminderAnnouncements
import app.hexavore.domain.reminder.ReminderJournal
import app.hexavore.domain.reminder.ReminderSettings
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton

/**
 * Les rappels, dans le fichier des pastilles : la même question, de quoi l'application peut
 * parler.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object ReminderModule {
    @Provides
    @Singleton
    fun stored(
        @Named(NOTICE_PREFERENCES) preferences: SharedPreferences,
        dispatchers: DispatcherProvider,
    ): StoredReminderSettings = StoredReminderSettings(preferences, dispatchers)

    @Provides
    fun reminders(stored: StoredReminderSettings): ReminderSettings = stored

    @Provides
    @Singleton
    fun announcements(
        @Named(NOTICE_PREFERENCES) preferences: SharedPreferences,
        dispatchers: DispatcherProvider,
    ): ReminderAnnouncements = StoredReminderAnnouncements(preferences, dispatchers)

    @Provides
    @Singleton
    fun journal(
        @Named(NOTICE_PREFERENCES) preferences: SharedPreferences,
        dispatchers: DispatcherProvider,
    ): ReminderJournal = StoredReminderJournal(preferences, dispatchers)
}
