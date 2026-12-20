package app.hexavore.core.testing

import app.hexavore.domain.reminder.ReminderAnnouncements

/** Les annonces faites, en mémoire. Vides au départ : pas de base posée. */
class InMemoryReminderAnnouncements : ReminderAnnouncements {
    private var stage: Int? = null
    private var adjustmentKcal: Int? = null

    override suspend fun announcedStage(): Int? = stage

    override suspend fun announceStage(stage: Int) {
        this.stage = stage
    }

    override suspend fun announcedAdjustment(): Int? = adjustmentKcal

    override suspend fun announceAdjustment(kcal: Int) {
        adjustmentKcal = kcal
    }
}
